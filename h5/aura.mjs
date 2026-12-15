const SERVICE = '53654010-a391-4a65-83fa-bc58084aca28';
const WRITE = '53654011-a391-4a65-83fa-bc58084aca28';
const INDICATE = '53654012-a391-4a65-83fa-bc58084aca28';
const BATTERY_SERVICE = 0x180f;
const INFO_SERVICE = 0x180a;
const DEVICE_KEY = 'myploom.h5.device.v1';
const PROFILES = { 1: 'delicate', 2: 'intense', 3: 'battery' };
const INFO_FIELDS = { model: 0x2a24, manufacturer: 0x2a29, firmware: 0x2a26, software: 0x2a28 };
const DECODE_TEXT = new TextDecoder('utf-8', { fatal: true });
const TELEMETRY = {
    battery: null,
    batteryLive: false,
    batteryHealth: null,
    charging: null,
    heating: false,
    deviceStatus: null,
    vibration: null,
    vibrationBusy: false,
    rssi: null,
    profile: null,
    smokingLogs: null,
    chargingLogs: null,
    refreshing: false,
};
const INFO_STATE = { model: null, manufacturer: null, firmware: null, software: null };

function browserStorage() {
    try {
        return globalThis.localStorage;
    } catch (error) {
        if (error.name !== 'SecurityError') throw error;
        return undefined;
    }
}

function rememberedID(storage) {
    try {
        return storage?.getItem(DEVICE_KEY) || null;
    } catch (error) {
        if (error.name !== 'SecurityError') throw error;
        return null;
    }
}

function saveID(storage, id) {
    try {
        storage?.setItem(DEVICE_KEY, id);
    } catch (error) {
        if (!['SecurityError', 'QuotaExceededError'].includes(error.name)) throw error;
    }
}

function deadline(promise, ms, signal) {
    let timer;
    let abort;
    return new Promise((resolve, reject) => {
        abort = () => reject(signal.reason);
        signal.addEventListener('abort', abort, { once: true });
        if (signal.aborted) abort();
        timer = setTimeout(() => reject(new DOMException('蓝牙回应超时。', 'TimeoutError')), ms);
        Promise.resolve(promise).then(resolve, reject);
    }).finally(() => {
        clearTimeout(timer);
        signal.removeEventListener('abort', abort);
    });
}

function littleWord(payload, offset = 0) {
    if (payload.length >= offset + 2) return payload[offset] | (payload[offset + 1] << 8);
    return null;
}

function statusOf(value) {
    if (value === undefined) return null;
    const highest = value ? 1 << (31 - Math.clz32(value)) : 0;
    if (highest === 0x40) return 0;
    return highest <= 0x20 ? highest : null;
}

function* parseFrames(value) {
    const bytes = new Uint8Array(value.buffer, value.byteOffset, value.byteLength);
    for (let start = 0; start + 1 < bytes.length;) {
        const length = bytes[start];
        const end = start + length + 1;
        if (!length || end > bytes.length) break;
        yield { opcode: bytes[start + 1], payload: bytes.subarray(start + 2, end) };
        start = end;
    }
}

function connectionError(error, selected) {
    if (error.name === 'NotFoundError') {
        return selected ? '未找到 AURA 蓝牙通道。请确认设备是 Ploom AURA。'
            : '未选择设备。请确认 AURA 蓝灯慢闪后重试。';
    }
    if (error.name === 'NotAllowedError' || error.name === 'SecurityError') {
        return '浏览器没有授予蓝牙访问权限。请在支持 Web Bluetooth 的浏览器中重新选择设备。';
    }
    if (error.name === 'NetworkError') {
        return '蓝牙连接失败。请让 AURA 靠近，并关闭可能正在连接它的其他应用。';
    }
    return error.message || '无法连接 AURA。';
}

export class AuraClient extends EventTarget {
    #bluetooth;
    #secure;
    #storage;
    #document;
    #state;
    #attempt = null;
    #recoveryTimer = null;
    #recoveryAttempt = null;
    #session = null;
    #device = null;
    #rememberedId;
    #possiblyVibrating = new Set();

    constructor({
        bluetooth = globalThis.navigator?.bluetooth,
        storage = browserStorage(),
        document = globalThis.document,
        secure = globalThis.isSecureContext !== false,
    } = {}) {
        super();
        this.#bluetooth = bluetooth;
        this.#secure = secure;
        this.#storage = storage;
        this.#document = document;
        this.#rememberedId = rememberedID(storage);
        this.#state = Object.freeze({
            ...TELEMETRY, ...INFO_STATE, deviceName: null,
            link: this.supported ? 'idle' : 'unsupported', error: null,
        });
    }

    get state() { return this.#state; }
    get supported() { return this.#secure && typeof this.#bluetooth?.requestDevice === 'function'; }
    get hasRememberedDevice() {
        return Boolean(this.#device || this.#rememberedId && typeof this.#bluetooth?.getDevices === 'function');
    }

    connect() {
        this.#cancelRecovery();
        // Calling requestDevice before yielding preserves the tap's transient activation.
        return this.#open(() => this.#bluetooth.requestDevice({
            filters: [{ services: [SERVICE] }, { namePrefix: 'Ploom' }, { namePrefix: 'PLOOM' }],
            optionalServices: [SERVICE, BATTERY_SERVICE, INFO_SERVICE],
        }));
    }

    reconnect() {
        this.#cancelRecovery();
        return this.#open(async signal => {
            if (this.#device) return this.#device;
            if (this.#rememberedId && typeof this.#bluetooth.getDevices === 'function') {
                const devices = await deadline(this.#bluetooth.getDevices(), 5_000, signal);
                const remembered = devices.find(device => device.id === this.#rememberedId);
                if (remembered) return remembered;
            }
            throw new Error('浏览器未保留该设备的访问权限。请点「连接设备」重新选择。');
        });
    }

    async disconnect() {
        this.#cancelRecovery();
        const session = this.#session;
        if (session && this.#state.link === 'ready' && this.#possiblyVibrating.has(session.device.id)) {
            await session.vibrationTask?.catch(() => {});
            if (this.#session === session && this.#possiblyVibrating.has(session.device.id)) {
                await this.setVibration(false);
            }
            if (this.#session !== session) return;
        }
        this.#attempt?.abort();
        this.#attempt = null;
        this.#close(session, 'disconnected');
    }

    #inForeground() {
        return this.#document?.visibilityState === 'visible';
    }

    #scheduleRecovery(device) {
        this.#recoveryTimer = setTimeout(() => {
            this.#recoveryTimer = null;
            if (this.#inForeground() && this.#device === device) {
                void this.#open(() => device, true);
            }
        }, 750);
    }

    #cancelRecovery() {
        clearTimeout(this.#recoveryTimer);
        this.#recoveryTimer = null;
        const attempt = this.#recoveryAttempt;
        this.#recoveryAttempt = null;
        if (attempt && this.#attempt === attempt && this.#state.link !== 'ready') {
            this.#attempt = null;
            attempt.abort();
            if (this.#session?.controller === attempt) this.#close(this.#session, 'disconnected');
            else this.#publish({ link: 'disconnected', error: null });
        }
    }

    async #open(select, recovering = false) {
        if (!this.supported) {
            this.#publish({
                link: 'unsupported',
                error: this.#secure ? '此浏览器不支持 Web Bluetooth。' : '请通过 HTTPS 或 localhost 打开此页。',
            });
            return false;
        }
        if (this.#attempt || this.#session) return false;
        const attempt = new AbortController();
        this.#attempt = attempt;
        if (recovering) this.#recoveryAttempt = attempt;
        let session = null;
        try {
            const selection = select(attempt.signal);
            this.#publish({ link: 'connecting', error: null });
            const device = await selection;
            if (attempt.signal.aborted) return false;
            if (recovering && !this.#inForeground()) {
                this.#cancelRecovery();
                return false;
            }
            if (!device?.gatt) throw new Error('所选设备没有可用的蓝牙 GATT 连接。');

            session = {
                device, controller: attempt, queue: Promise.resolve(),
                server: null, tx: null, rx: null, reply: null, vibrationStop: null, vibrationTask: null,
                modeSource: null, observedUse: false, recovering, lastTransition: null,
            };
            this.#session = session;
            this.#listen(session);
            const previous = this.#device?.id === device.id ? this.#state : null;
            this.#publish({
                ...TELEMETRY, ...INFO_STATE,
                battery: previous?.battery ?? null,
                deviceName: device.name || 'Ploom AURA',
            });
            attempt.signal.throwIfAborted();
            const connection = device.gatt.connect();
            connection.then(() => {
                if (attempt.signal.aborted && this.#session?.device !== device && device.gatt.connected) {
                    device.gatt.disconnect();
                }
            }, () => {});
            session.server = await deadline(connection, 15_000, attempt.signal);
            const service = await this.#gatt(session, () => session.server.getPrimaryService(SERVICE));
            session.tx = await this.#gatt(session, () => service.getCharacteristic(WRITE));
            session.rx = await this.#gatt(session, () => service.getCharacteristic(INDICATE));
            if (!session.tx.properties.write || typeof session.tx.writeValueWithResponse !== 'function') {
                throw new Error('浏览器或设备不支持 AURA 需要的带回应蓝牙写入。');
            }
            session.rx.addEventListener('characteristicvaluechanged', session.onValue);
            await this.#gatt(session, () => session.rx.startNotifications());
            await this.#write(session, 0xe3, 0);
            this.#device = device;
            this.#rememberedId = device.id;
            saveID(this.#storage, device.id);
            this.#publish({ link: 'ready', error: null });
            void this.#restoreVibrationAndRefresh(session);
            return true;
        } catch (error) {
            if (!attempt.signal.aborted) this.#close(session, 'error', connectionError(error, session !== null));
            return false;
        } finally {
            if (this.#attempt === attempt) this.#attempt = null;
            if (this.#recoveryAttempt === attempt) this.#recoveryAttempt = null;
        }
    }

    #listen(session) {
        session.onValue = event => {
            if (this.#session === session && event.target.value) this.#receive(session, event.target.value);
        };
        session.onDisconnect = () => {
            if (this.#session === session && !session.device.gatt.connected) {
                // Recovered sessions get no further automatic attempts, even if the link flaps.
                if (!session.recovering && this.#state.link === 'ready' && this.#inForeground()) {
                    this.#scheduleRecovery(session.device);
                }
                this.#close(session, 'disconnected', '设备已断开。可尝试重新连接。', false);
            }
        };
        session.onVisibility = () => {
            if (this.#document.hidden && session.recovering && this.#state.link === 'connecting') {
                this.#cancelRecovery();
            } else if (this.#document.hidden && this.#possiblyVibrating.has(session.device.id)) {
                void this.setVibration(false);
            }
        };
        session.device.addEventListener('gattserverdisconnected', session.onDisconnect);
        this.#document?.addEventListener('visibilitychange', session.onVisibility);
    }

    #close(session, link, error = null, disconnect = true) {
        if (session && this.#session !== session) return;
        if (session) {
            this.#session = null;
            session.controller.abort();
            clearTimeout(session.vibrationStop);
            session.rx?.removeEventListener('characteristicvaluechanged', session.onValue);
            session.device.removeEventListener('gattserverdisconnected', session.onDisconnect);
            this.#document?.removeEventListener('visibilitychange', session.onVisibility);
            if (disconnect) session.device.gatt.disconnect();
        }
        this.#publish({ ...TELEMETRY, battery: this.#state.battery, link, error });
    }

    async #gatt(session, operation) {
        const signal = session.controller.signal;
        signal.throwIfAborted();
        try {
            const result = await deadline(operation(), 5_000, signal);
            signal.throwIfAborted();
            return result;
        } catch (error) {
            if (error.name === 'TimeoutError') this.#close(session, 'error', error.message);
            throw error;
        }
    }

    #write(session, opcode, parameter) {
        return this.#gatt(session, () => session.tx.writeValueWithResponse(Uint8Array.of(2, opcode, parameter)));
    }

    async #optional(session, operation) {
        try {
            return await this.#gatt(session, operation);
        } catch (error) {
            if (['NotFoundError', 'NotSupportedError', 'SecurityError'].includes(error.name)) return null;
            throw error;
        }
    }

    async #query(session, opcode, parameter, command, accepts = () => true, timeout = 1_200) {
        let resolve;
        const response = new Promise(done => { resolve = done; });
        const reply = { command, accepts, resolve };
        session.reply = reply;
        try {
            await this.#write(session, opcode, parameter);
            return await deadline(response, timeout, session.controller.signal);
        } catch (error) {
            if (error.name === 'TimeoutError' && !session.controller.signal.aborted) return null;
            throw error;
        } finally {
            if (session.reply === reply) session.reply = null;
        }
    }

    #enqueue(session, action) {
        const result = session.queue.then(() => {
            session.controller.signal.throwIfAborted();
            return action();
        });
        session.queue = result.catch(() => {});
        return result;
    }

    async #restoreVibrationAndRefresh(session) {
        if (this.#session !== session) return;
        if (this.#possiblyVibrating.has(session.device.id)) await this.setVibration(false);
        if (this.#session === session) await this.refresh();
    }

    async refresh() {
        const session = this.#session;
        if (!session || this.#state.link !== 'ready' || this.#state.refreshing) return false;
        this.#publish({ refreshing: true, batteryLive: false, profile: null, error: null });
        try {
            await this.#enqueue(session, async () => {
                const service = await this.#optional(session, () => session.server.getPrimaryService(BATTERY_SERVICE));
                const level = service && await this.#optional(session, () => service.getCharacteristic(0x2a19));
                const value = level?.properties.read && await this.#optional(session, () => level.readValue());
                const percent = value?.byteLength ? value.getUint8(0) : null;
                if (percent !== null && percent <= 100) {
                    this.#publish({ battery: percent, batteryLive: true });
                } else {
                    await this.#query(session, 0x7b, 0, 0x3c, payload => {
                        const level = littleWord(payload);
                        return level !== null && level <= 100;
                    });
                }
                await this.#write(session, 0x7c, 0);
                await this.#write(session, 0xfd, 0);
                session.modeSource = null;
                const source = await this.#query(session, 0xa2, 0, 0x3d, payload => payload[0] === 0 || payload[0] === 1);
                if (source?.[0] === 1) {
                    await this.#query(session, 0xa3, 0, 0x3e, payload => payload.length >= 2);
                }
                await this.#readInfo(session);
            });
            return true;
        } catch (error) {
            if (this.#session === session) this.#publish({ error: connectionError(error, true) });
            return false;
        } finally {
            if (this.#session === session) this.#publish({ refreshing: false });
        }
    }

    async #readInfo(session) {
        const service = await this.#optional(session, () => session.server.getPrimaryService(INFO_SERVICE));
        if (!service) {
            this.#publish(INFO_STATE);
            return;
        }
        const fields = { ...INFO_STATE };
        for (const [key, uuid] of Object.entries(INFO_FIELDS)) {
            const characteristic = await this.#optional(session, () => service.getCharacteristic(uuid));
            if (!characteristic?.properties.read) continue;
            const value = await this.#optional(session, () => characteristic.readValue());
            if (!value?.byteLength) continue;
            try {
                const text = DECODE_TEXT.decode(value).replace(/\0+$/, '').trim();
                if (text && !/[\p{Cc}]/u.test(text)) fields[key] = text;
            } catch (error) {
                if (!(error instanceof TypeError)) throw error;
            }
        }
        this.#publish(fields);
    }

    async setVibration(enabled) {
        const session = this.#session;
        if (!session || this.#state.link !== 'ready' || this.#state.vibrationBusy) return false;
        if (enabled && this.#state.heating) return false;
        const id = session.device.id;
        if (!enabled && !this.#possiblyVibrating.has(id)) return false;
        this.#publish({ vibrationBusy: true, vibration: null, error: null });
        const operation = this.#enqueue(session, () => {
            if (enabled) {
                if (this.#state.heating) throw new Error('设备正在加热，暂不能找设备。');
                this.#possiblyVibrating.add(id);
                clearTimeout(session.vibrationStop);
                session.vibrationStop = setTimeout(() => void this.setVibration(false), 30_000);
            }
            return this.#query(session, 0x79, enabled ? 1 : 0, 0x7a,
                payload => payload.length > 0 && (payload[0] === 0) === enabled, 4_000);
        });
        session.vibrationTask = operation;
        try {
            const report = await operation;
            if (!report && this.#session === session) this.#publish({ error: '设备未确认震动状态。' });
            return Boolean(report);
        } catch (error) {
            if (this.#session === session) this.#publish({ error: connectionError(error, true) });
            return false;
        } finally {
            session.vibrationTask = null;
            if (this.#session === session) {
                this.#publish({ vibrationBusy: false });
                if (enabled && this.#document?.hidden && this.#possiblyVibrating.has(id)) {
                    void this.setVibration(false);
                }
            }
        }
    }

    #receive(session, value) {
        for (const { opcode, payload } of parseFrames(value)) {
            if (this.#session !== session) break;
            const reply = session.reply;
            const matched = reply?.command === opcode && reply.accepts(payload);
            this.#applyFrame(session, opcode, payload, matched);
            if (matched) reply.resolve(payload.slice());
        }
    }

    #applyFrame(session, opcode, payload, matched) {
        switch (opcode) {
            case 0x30:
                if (this.#state.charging === null && payload[4] & 0x10) this.#publish({ charging: true });
                if (this.#state.deviceStatus === null) {
                    if (payload[4] & 0x20) this.#publish({ deviceStatus: 4, heating: true });
                    else if (payload[4] & 0x40) this.#publish({ deviceStatus: 2, heating: true });
                }
                break;
            case 0x31:
                this.#heat(session, statusOf(payload[0]), statusOf(payload[1]));
                break;
            case 0x33:
                if (payload[0] <= 100) this.#publish({ batteryHealth: payload[0] });
                break;
            case 0x34:
                if (payload[1] <= 7) this.#publish({ charging: payload[1] < 7 });
                break;
            case 0x35:
                if (payload.length >= 4) this.#publish({
                    smokingLogs: littleWord(payload),
                    chargingLogs: littleWord(payload, 2),
                });
                break;
            case 0x3c: {
                const percent = littleWord(payload);
                if (percent !== null && percent <= 100) this.#publish({ battery: percent, batteryLive: true });
                break;
            }
            case 0x3d:
                if (matched) {
                    session.modeSource = payload[0];
                    this.#publish({ profile: payload[0] === 0 ? 'balanced' : null });
                }
                break;
            case 0x3e:
                if (matched && session.modeSource === 1) this.#publish({ profile: PROFILES[payload[1]] ?? null });
                break;
            case 0x7a:
                if (payload.length && this.#possiblyVibrating.has(session.device.id) &&
                    (matched || session.reply?.command !== 0x7a)) {
                    const active = payload[0] === 0;
                    this.#publish({ vibration: active });
                    if (!active) {
                        this.#possiblyVibrating.delete(session.device.id);
                        clearTimeout(session.vibrationStop);
                    }
                }
                break;
            case 0xf0:
                if (payload.length) this.#publish({ heating: true });
                break;
            case 0xfc: {
                const rssi = payload[0] > 127 ? payload[0] - 256 : payload[0];
                if (rssi >= -127 && rssi <= 0) this.#publish({ rssi });
                break;
            }
        }
    }

    #heat(session, status, previous) {
        if (status === null) return;
        const prior = previous ?? session.lastTransition;
        session.lastTransition = status;
        if (status === 4 && prior !== null && prior !== 4 && this.#state.link === 'ready') {
            session.observedUse = true;
        }
        this.#publish({ deviceStatus: status, heating: status === 2 || status === 4 });
        if (status === 0 && session.observedUse && this.#session === session) {
            session.observedUse = false;
            this.dispatchEvent(new CustomEvent('sessioncomplete', { detail: { date: new Date() } }));
        }
    }

    #publish(changes) {
        if (!Object.keys(changes).some(key => changes[key] !== this.#state[key])) return;
        this.#state = Object.freeze({ ...this.#state, ...changes });
        this.dispatchEvent(new CustomEvent('statechange', { detail: this.#state }));
    }
}
