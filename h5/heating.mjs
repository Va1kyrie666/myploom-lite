export const CUSTOM_LIMITS = Object.freeze({
    temperature: Object.freeze({ min: 240, max: 320 }),
    duration: Object.freeze({ min: 30, max: 255 }),
});

const NO_SLOPE = 1_000;
const DELICATE_VOLTS = [3390, 3435, 3520, 4775, 4730, 4593];
const DELICATE_THRESHOLDS = [3340, 3315, 3300];

function preset(id, slot, d, volts, thresholds, d4, d5, steps) {
    return Object.freeze({
        id, slot, d, d4, d5,
        volts: Object.freeze(volts), thresholds: Object.freeze(thresholds),
        steps: Object.freeze(steps.map(([duration, temperature, gradient = NO_SLOPE]) =>
            Object.freeze({ duration, temperature, gradient }))),
    });
}

const FACTORY = Object.freeze({ id: 'balanced', slot: 0, steps: Object.freeze([]) });
const DELICATE = preset('delicate', 1, 19, DELICATE_VOLTS, DELICATE_THRESHOLDS, 24, 20_000, [
    [60, 300], [19, 300], [15, 300, -0.013], [15, -220],
    [9, 221], [231, 240, 0.009], [75, 250, 0.009], [15, 0, 0.025],
]);
const INTENSE = preset('intense', 2, 23, [3425, 3470, 3555, 4810, 4765, 4628], [3375, 3350, 3335], 29, 23_100, [
    [60, 320], [23, 320], [20, 320, -0.01], [11, -255], [6, 256], [143, 275, 0.009],
]);
const BATTERY = preset('battery', 3, 18, DELICATE_VOLTS, DELICATE_THRESHOLDS, 24, 22_100, [
    [60, 320], [18, 320], [20, 320, -0.012], [14, -245],
    [7, 245], [4, 245, 0.01], [110, 240, 0.009], [25, 255, 0.009],
]);

function adjustingHold(base, id, temperature, duration) {
    const hold = base.steps.reduce((longest, step, index) => {
        if (step.temperature > 0 && step.duration >= 30 &&
            (longest === -1 || step.duration > base.steps[longest].duration)) return index;
        return longest;
    }, -1);
    const steps = base.steps.slice();
    steps[hold] = Object.freeze({ ...steps[hold], temperature, duration });
    return Object.freeze({ ...base, id, base: base.id, steps: Object.freeze(steps) });
}

const COMPARISON = adjustingHold(DELICATE, 'iqos', 245, 231);
export const HEAT_PROFILES = Object.freeze([FACTORY, DELICATE, INTENSE, BATTERY, COMPARISON]);

export function customProfile(baseId, temperature, duration) {
    const base = [DELICATE, INTENSE, BATTERY].find(profile => profile.id === baseId);
    const within = (value, { min, max }) => Number.isInteger(value) && value >= min && value <= max;
    if (!base || !within(temperature, CUSTOM_LIMITS.temperature) || !within(duration, CUSTOM_LIMITS.duration)) return null;
    return adjustingHold(base, 'custom', temperature, duration);
}

export function encodeFrame(opcode, payload = []) {
    return Uint8Array.of(payload.length + 1, opcode, ...payload);
}

function words(values, byteCount = 2) {
    const bytes = new Uint8Array(values.length * byteCount);
    const view = new DataView(bytes.buffer);
    values.forEach((value, index) => {
        const offset = index * byteCount;
        if (byteCount === 2) view.setUint16(offset, value, true);
        else view.setInt32(offset, value, true);
    });
    return bytes;
}

function resistance(temperature, calibration) {
    if (temperature === 0) return 0;
    const target = Math.abs(temperature);
    const fixed = { 245: 3, 250: 2, 275: 1, 320: 14 }[target];
    const slope = (calibration[11] * (320 - target) / 75 + calibration[15] * (target - 245) / 75) / 1_000;
    const corrected = target === 300 ? 306 : target;
    const unrounded = calibration[3] + slope * (calibration[7] / calibration[8]) * (corrected - calibration[4] / 10);
    const magnitude = fixed === undefined ? Math.sign(unrounded) * Math.floor(Math.abs(unrounded) + 0.5) : calibration[fixed];
    return Math.sign(temperature) * magnitude;
}

function leafletFor(key) {
    if (key < 1122 || key > 1330) return null;
    return [[1294, 60], [1269, 62], [1245, 64], [1195, 65], [1171, 66], [1146, 68], [1122, 70]]
        .find(([minimum]) => key >= minimum)?.[1] ?? null;
}

const EMPTY_STEP = { duration: 0, temperature: 0, gradient: 0 };

/** Encode the native clients' 38-frame transaction using this device's A5 calibration. */
export function profileFrames(recipe, calibration) {
    if (recipe.slot === 0) return [encodeFrame(0xa4, [0])];
    if (calibration?.length !== 20 || !calibration[8]) return null;
    const leaflet = leafletFor(calibration[7]);
    if (leaflet === null) return null;

    const frames = [];
    for (let index = 0; index < 20; index++) {
        const { duration, temperature, gradient } = recipe.steps[index] ?? EMPTY_STEP;
        const value = resistance(temperature, calibration);
        if (temperature && (Math.sign(value) !== Math.sign(temperature) || Math.abs(value) > 0x7fff)) return null;
        frames.push(encodeFrame(0xa7 + index, [
            ...(index === 0 ? [1] : []), ...words([value]), duration,
            ...words([temperature]), ...words([Math.trunc(gradient * 1_000)], 4), 0xff,
        ]));
    }

    const { slot, d, volts, thresholds, d4, d5 } = recipe;
    return frames.concat([
        encodeFrame(0xbb, [slot, 0, 15, recipe.steps.length, d, 0, ...words([2215, 2176])]),
        encodeFrame(0xbc, words([100, 10, 10], 4)),
        encodeFrame(0xbd, words([100, 10], 4)),
        encodeFrame(0xbe, words([0, 0, 0, 150, 140, 117])),
        encodeFrame(0xc7, words(volts)),
        encodeFrame(0xc8, words([64, 65, 68, 64, 65, 68])),
        encodeFrame(0xc9, words([...thresholds, ...thresholds, 70, 75, 85])),
        encodeFrame(0xd4, new Uint8Array(10).fill(d4)),
        encodeFrame(0xd5, words(Array(5).fill(d5))),
        encodeFrame(0xd6, words(Array(5).fill(d5))),
        encodeFrame(0xd7, new Uint8Array(10)),
        encodeFrame(0xd8, new Uint8Array(10)),
        encodeFrame(0xfb, [0]),
        encodeFrame(0xcb, [1, 92, 3, 80, 55, 8, 8, 70, leaflet, 165, 13, 219, 26, 60, 100, 0, 10]),
        encodeFrame(0xcc, [1, 20, 5, 100, 0, 0, 10, 238, 2, 144, 31, 238, 2, 144, 31, 0, 0]),
        encodeFrame(0xcd, [1, 232, 3, 0, 0, 45, 7, 232, 3, 25, 1, 223, 0, 222, 3]),
        encodeFrame(0xce, [1, 160, 15, 208, 7, 62, 168, 11]),
        encodeFrame(0xa4, [1]),
    ]);
}
