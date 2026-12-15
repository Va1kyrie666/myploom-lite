import { AuraClient } from './aura.mjs';
import { CUSTOM_LIMITS, HEAT_PROFILES, customProfile } from './heating.mjs';

const copy = {
  navigation: ['页面导航', 'Pages'],
  device: ['设备', 'Device'],
  deviceCaption: ['设备状态与外观', 'Device status and appearance'],
  heat: ['加热', 'Heating'],
  usage: ['统计', 'Usage'],
  guide: ['连接指南', 'Pairing guide'],
  close: ['关闭', 'Close'],
  connectionHeading: ['蓝牙连接', 'Bluetooth connection'],
  ready: ['已连接', 'Connected'],
  idle: ['未连接', 'Offline'],
  connecting: ['连接中', 'Connecting'],
  unsupported: ['浏览器不支持', 'Unavailable'],
  error: ['连接失败', 'Connection failed'],
  demo: ['查看演示', 'View demo'],
  demoExit: ['退出演示', 'Exit demo'],
  demoStatus: ['演示', 'Demo'],
  demoBadge: ['演示数据', 'Demo data'],
  demoDescription: ['演示用于查看界面和动效，统计使用独立的示例数据。', 'Explore the interface and effects with separate sample data.'],
  connect: ['连接 AURA', 'Connect AURA'],
  reconnect: ['重新连接', 'Reconnect'],
  disconnect: ['断开连接', 'Disconnect'],
  chooseHelp: ['让 AURA 蓝灯慢闪，再从浏览器弹窗选择设备。', 'Wait for your AURA to blink blue, then select it in the browser’s device chooser.'],
  connectHelp: ['正在建立蓝牙连接，保持设备靠近。', 'Connecting over Bluetooth. Keep the device nearby.'],
  readyHelp: ['设备已连接，状态以蓝牙回读为准。', 'Device connected. Status updates come from Bluetooth.'],
  unsupportedHelp: ['此浏览器无法访问 Web Bluetooth。iPhone 和 iPad 可用 Bluefy，Android 可用 Chrome，电脑可用支持 Web Bluetooth 的 Chromium 浏览器。也可在此查看演示。', 'This browser cannot access Web Bluetooth. Use Bluefy on iPhone or iPad, Chrome on Android, or a Chromium browser with Web Bluetooth on desktop. You can also view the demo here.'],
  insecureHelp: ['蓝牙连接需要 HTTPS 或 localhost。iPhone 和 iPad 请在 Bluefy 中打开 HTTPS 地址。', 'Bluetooth requires HTTPS or localhost. On iPhone or iPad, open the HTTPS address in Bluefy.'],
  errorHelp: ['请检查蓝牙权限及设备配对状态后重试。', 'Check the Bluetooth permission and device pairing state, then try again.'],
  pairGuide: ['打开配对指南', 'Open pairing guide'],
  pairGuideTitle: ['连接指南', 'Pairing guide'],
  pairGuideCaption: ['让浏览器找到你的 AURA', 'Help your browser find AURA'],
  guideClose: ['先合上滑盖', 'Close the lid'],
  guideCloseDetail: ['确认设备有电并拔掉充电线，合上滑盖后留意白灯。', 'Make sure the device has power, unplug the cable, and look for the white light when you close the lid.'],
  guideBlue: ['按住白灯下方约 5–10 秒', 'Hold the button below the white light for 5–10 seconds'],
  guideBlueDetail: ['趁白灯还亮着按住实体按键，看到蓝灯慢闪后松手。', 'Press while the white light is still on. Release when the blue light starts blinking slowly.'],
  guideChoose: ['在浏览器中选择 AURA', 'Choose AURA in the browser'],
  guideChooseDetail: ['返回设备页，点「连接 AURA」，从系统弹窗选中设备。', 'Return to Device, select Connect AURA, then choose the device in the Bluetooth prompt.'],
  goDevice: ['返回设备页', 'Back to device'],
  guideSupported: ['浏览器需要由你点击连接后授权。若设备正在连接其他客户端，请先断开。', 'Click Connect to grant permission in the browser. Disconnect any other app already connected to the device.'],
  consentTitle: ['连接确认', 'Before connecting'],
  consentText: ['我已年满 20 岁，并且是这台 Ploom AURA 的合法所有人。', 'I am at least 20 years old and the legal owner of this Ploom AURA.'],
  acceptConnect: ['确认并选择设备', 'Confirm and continue'],
  previewPose: ['切换姿态预览', 'Cycle pose preview'],
  closedPose: ['预览 · 合盖', 'Preview · closed'],
  openPose: ['预览 · 开盖', 'Preview · open'],
  chargingPose: ['预览 · 充电', 'Preview · charging'],
  pending: ['待连接', 'Awaiting connection'],
  standby: ['待机', 'Idle'],
  heating: ['加热中', 'Heating'],
  preheating: ['预热中', 'Preheating'],
  deviceError: ['设备报告异常', 'Device reported an error'],
  charge: ['充电状态', 'Charging status'],
  charging: ['充电中', 'Charging'],
  notCharging: ['未充电', 'Not charging'],
  unknown: ['未上报', 'Unavailable'],
  profile: ['加热模式', 'Heat profile'],
  balanced: ['均衡', 'Balanced'],
  delicate: ['柔和', 'Delicate'],
  intense: ['浓烈', 'Intense'],
  battery: ['省电', 'Battery Saver'],
  factoryProfile: ['出厂曲线', 'Factory curve'],
  delicateRange: ['240–300 °C', '240–300 °C'],
  intenseRange: ['275–320 °C', '275–320 °C'],
  batteryRange: ['240–320 °C', '240–320 °C'],
  iqos: ['IQOS 风味对照', 'IQOS flavor comparison'],
  iqosHold: ['保持段 245 °C · 231 秒', 'Hold at 245 °C · 231 s'],
  iqosNote: ['请使用兼容 AURA 的 Ploom 烟弹。', 'Use Ploom sticks compatible with AURA.'],
  custom: ['自定义曲线', 'Custom curve'],
  customBase: ['基础模式', 'Base profile'],
  holdTemperature: ['保持温度', 'Hold temperature'],
  holdDuration: ['保持时长', 'Hold duration'],
  currentProfile: ['当前模式', 'Current profile'],
  chooseProfile: ['选择模式', 'Choose a profile'],
  readProfile: ['重新读取', 'Read again'],
  applyProfile: ['写入所选模式', 'Write selected profile'],
  applyCustom: ['写入自定义曲线', 'Write custom curve'],
  curvePreview: ['曲线预览', 'Curve preview'],
  writeProgress: ['写入进度', 'Write progress'],
  heatConnect: ['连接 AURA 后可写入配方。', 'Connect AURA to write a profile.'],
  heatDemo: ['演示模式可查看曲线，连接真机后可写入。', 'Explore curves in demo mode. Connect AURA to write a profile.'],
  heatWaitIdle: ['请取出烟弹，等待设备回到待机。', 'Remove the stick and wait for AURA to return to idle.'],
  heatUnplug: ['请拔掉充电线后再写入。', 'Unplug the charging cable before writing.'],
  heatChargeUnknown: ['等待设备确认充电线状态。', 'Waiting for AURA to report the charger status.'],
  heatWait: ['设备正在读取或执行其他操作，请稍候。', 'Wait for the current device operation to finish.'],
  heatReady: ['写入前请取出烟弹。', 'Remove the stick before writing.'],
  heatWrite: ['正在写入…', 'Writing…'],
  heatCalibration: ['正在读取设备标定…', 'Reading device calibration…'],
  heatReadback: ['等待设备应答并回读模式…', 'Waiting for the device response and profile readback…'],
  heatConfirmed: ['设备已确认切换模式。', 'AURA confirmed the profile change.'],
  heatUnconfirmed: ['未收到完整确认。请重新读取当前模式。', 'Confirmation was incomplete. Read the current profile again.'],
  heatRejected: ['设备拒绝写入。', 'AURA rejected the write.'],
  heatMismatch: ['设备回读的模式与写入目标不一致。', 'AURA reported a different profile.'],
  heatCalibrationUnavailable: ['没有读到可用的设备标定，未发送配方。', 'Valid device calibration was unavailable. The profile was not sent.'],
  heatSendFailed: ['写入中断。请重新读取当前模式。', 'The write did not finish. Read the current profile again.'],
  heatInterrupted: ['连接或设备状态改变，写入中断。', 'The connection or device state changed during the write.'],
  heatNotReady: ['设备暂未确认待机并拔线。', 'AURA has not confirmed that it is idle and unplugged.'],
  heatInvalid: ['配方参数无效。', 'The profile parameters are invalid.'],
  profileNote: ['槽位无法区分预设、自定义或 IQOS 风味对照。', 'The slot cannot identify a preset, custom curve or IQOS flavor comparison.'],
  liveBattery: ['当前电量', 'Current battery'],
  cachedBattery: ['上次收到的电量', 'Last received battery'],
  unavailableBattery: ['电量未读取', 'Battery unavailable'],
  demoBattery: ['演示电量', 'Demo battery'],
  colors: ['机身颜色', 'Body color'],
  refresh: ['刷新状态', 'Refresh status'],
  refreshing: ['读取中', 'Reading'],
  refreshHint: ['电量、固件和加热模式', 'Battery, firmware and profile'],
  vibrate: ['震动找机', 'Find device'],
  stopVibrate: ['停止震动', 'Stop vibration'],
  confirming: ['等待设备确认', 'Waiting for confirmation'],
  vibrating: ['设备已确认震动', 'Vibration confirmed'],
  vibrationStopped: ['设备已确认停止', 'Stop confirmed'],
  deviceInfo: ['设备信息', 'Device information'],
  model: ['型号', 'Model'],
  firmware: ['固件版本', 'Firmware'],
  software: ['软件版本', 'Software'],
  manufacturer: ['制造商', 'Manufacturer'],
  usageTitle: ['使用统计', 'Usage'],
  usageCaption: ['最近七天的加热记录', 'Heat sessions over the last seven days'],
  week: ['最近 7 天', 'Last 7 days'],
  completed: ['已完成加热', 'Completed heat sessions'],
  weekEmpty: ['本浏览器还没有记录到完整加热。', 'This browser hasn’t recorded a completed heat session yet.'],
  daily: ['每日明细', 'Daily breakdown'],
  usageLocal: ['统计仅包含网页在连接期间记录的完整加热，不补录设备中的历史。', 'Only complete sessions observed while the page is connected are counted. Device history is not imported.'],
  usageMemory: ['此浏览器的本地存储不可用，记录会在关闭页面后丢失。', 'Browser storage is unavailable. Records from this page will be lost when it closes.'],
  footer: ['非官方客户端 · 使用记录保留在此浏览器', 'Unofficial client · Usage data stays in this browser'],
  footerMemory: ['非官方客户端', 'Unofficial client'],
};

const colors = [
  ['jet-black', '曜石黑', 'Jet Black', '#4a4d54'],
  ['rose-gold', '玫瑰金', 'Rose Gold', '#d7aea5'],
  ['navy-blue', '海军蓝', 'Navy Blue', '#5376a5'],
  ['silver', '月光银', 'Luna Silver', '#bfc6d0'],
  ['glacier-white', '冰川白', 'Glacier White', '#f6f6f1'],
  ['amber-haze', '琥珀黄', 'Amber Haze', '#f5c54c'],
  ['bronze-royal', '皇家铜', 'Bronze Royal', '#c08d68'],
  ['aqua-green', '水漾绿', 'Aqua Green', '#519680'],
  ['purple-dusk', '暮光紫', 'Purple Dusk', '#8057a6'],
  ['fuchsia-flare', '艳粉色', 'Fuchsia Flare', '#df5397'],
  ['crimson-red', '绯红', 'Crimson Red', '#cc304a'],
  ['teal-electric-pop', '电光青', 'Teal Electric Pop', '#28c2bc'],
  ['urban-borealis', '都市极光', 'Urban Borealis', '#8558ab', '#368c7b'],
];

const key = {
  language: 'myploom.h5.language.v1',
  color: 'myploom.h5.color.v1',
  usage: 'myploom.h5.usage.v1',
  consent: 'myploom.h5.owner-confirmation.v1',
};
let storageAccessible = true;
function readStorage(name) {
  try {
    return localStorage.getItem(name);
  } catch (error) {
    if (error.name !== 'SecurityError') throw error;
    storageAccessible = false;
    return null;
  }
}

function writeStorage(name, value) {
  try {
    localStorage.setItem(name, value);
  } catch (error) {
    if (!['SecurityError', 'QuotaExceededError'].includes(error.name)) throw error;
    storageAccessible = false;
  }
}

function readCounts() {
  const stored = readStorage(key.usage);
  if (stored === null) return {};
  try {
    const counts = JSON.parse(stored);
    if (!counts || Array.isArray(counts) || typeof counts !== 'object') return {};
    return counts;
  } catch (error) {
    if (!(error instanceof SyntaxError)) throw error;
    return {};
  }
}

const $ = id => document.getElementById(id);
const chosenLanguage = readStorage(key.language);
let english = ['en', 'zh'].includes(chosenLanguage) ? chosenLanguage === 'en' : !navigator.language.startsWith('zh');
const t = name => copy[name][english ? 1 : 0];
const locale = () => english ? 'en-US' : 'zh-CN';
const dateKey = date => [date.getFullYear(), date.getMonth() + 1, date.getDate()].join('-');
const localDate = (now, offset) => new Date(now.getFullYear(), now.getMonth(), now.getDate() + offset);
const client = new AuraClient();
const counts = readCounts();
let color = colors.find(item => item[0] === readStorage(key.color)) ?? colors[3];
let accepted = readStorage(key.consent) === 'yes';
let pendingAction = null;
let demo = false;
let preview = null;
let usageDate = null;
let usageTotalShown = null;
let lastActionFailed = false;
let heatRequestFailed = false;
let selectedHeatProfile = 'delicate';
let shownHeatCurve = null;

const poseNames = {
  closed: 'closedPose',
  open: 'openPose',
  charging: 'chargingPose',
};
const pages = ['device', 'heat', 'usage', 'guide'];
const heatSlots = { 1: 'delicate', 2: 'intense', 3: 'battery' };
const heatResults = {
  confirmed: 'heatConfirmed',
  unconfirmed: 'heatUnconfirmed',
  rejected: 'heatRejected',
  mismatch: 'heatMismatch',
  calibrationUnavailable: 'heatCalibrationUnavailable',
  sendFailed: 'heatSendFailed',
  interrupted: 'heatInterrupted',
  notReady: 'heatNotReady',
  invalid: 'heatInvalid',
};
const sampleCounts = [1, 0, 2, 1, 0, 2, 1];
const demoState = {
  ...client.state, link: 'idle', battery: 82, batteryLive: false,
  charging: false, profile: 'balanced', error: null,
};

function text(id, value) {
  const node = $(id);
  if (node.textContent !== value) node.textContent = value;
}

function show(id, visible) {
  $(id).hidden = !visible;
}

function localize() {
  document.documentElement.lang = english ? 'en' : 'zh-CN';
  for (const node of document.querySelectorAll('[data-text]')) node.textContent = t(node.dataset.text);
  for (const node of document.querySelectorAll('[data-aria]')) node.setAttribute('aria-label', t(node.dataset.aria));
  text('language', english ? '中文' : 'EN');
  $('language').setAttribute('aria-label', english ? '切换为简体中文' : 'Switch to English');
  paintColors();
  render();
}

function setColor(element, [, , , start, end = start]) {
  element.style.setProperty('--shell-start', start);
  element.style.setProperty('--shell-end', end);
}

function paintColors() {
  const options = colors.map(item => {
    const option = document.createElement('button');
    const swatch = document.createElement('span');
    const name = document.createElement('span');
    option.type = 'button';
    option.className = 'color-option';
    option.dataset.color = item[0];
    option.setAttribute('aria-pressed', String(item === color));
    swatch.className = 'color-swath';
    setColor(swatch, item);
    name.textContent = item[english ? 2 : 1];
    option.append(swatch, name);
    return option;
  });
  $('color-list').replaceChildren(...options);
  setColor($('device-render'), color);
  setColor($('color-chip'), color);
  $('device-render').querySelector('.shell-finish').hidden = color[0] === 'silver';
  text('color-name', color[english ? 2 : 1]);
}

function updatePose(state) {
  const live = state.link === 'ready';
  const pose = preview ?? (live && state.charging === true ? 'charging' : 'closed');
  const render = $('device-render');
  if (render.dataset.pose !== pose) {
    render.dataset.pose = pose;
    const asset = `./assets/aura-${pose}.webp`;
    render.style.setProperty('--render', `url("${asset}")`);
    $('hero-art').src = asset;
  }
  $('hero-visual').toggleAttribute('data-charging', pose === 'charging');
  let label = 'pending';
  if (preview) label = poseNames[preview];
  else if (demo) label = 'demoStatus';
  else if (live) {
    if (state.heating) label = 'heating';
    else if (state.charging === true) label = 'charging';
    else if (state.deviceStatus === 2) label = 'preheating';
    else if ([0x10, 0x20].includes(state.deviceStatus)) label = 'deviceError';
    else if (state.deviceStatus === 0) label = 'standby';
    else label = 'unknown';
  }
  text('hero-mode', t(label));
}

function profileDisplay(state) {
  if (state.profile) return t(state.profile);
  const slot = heatSlots[state.profileSlot];
  if (!slot) return '—';
  return english ? `${t(slot)} slot` : `${t(slot)}槽位`;
}

function renderDevice() {
  const state = demo ? demoState : client.state;
  const ready = state.link === 'ready';
  const connecting = state.link === 'connecting';
  const badge = demo ? 'demoStatus' : state.link === 'disconnected' ? 'idle' : state.link;
  $('connection-badge').className = `connection-badge ${demo ? 'demo' : state.link}`;
  text('connection-text', t(badge));
  text('device-title', state.deviceName || 'Ploom AURA');
  text('device-caption', state.model && state.deviceName !== state.model ? state.model : t('deviceCaption'));
  updatePose(state);
  text('battery-value', state.battery === null ? '—' : String(state.battery));
  show('battery-unit', state.battery !== null);
  text('battery-label', t(demo ? 'demoBattery'
    : state.refreshing ? 'refreshing'
      : ready && state.batteryLive ? 'liveBattery'
        : state.battery !== null ? 'cachedBattery' : 'unavailableBattery'));

  const support = globalThis.isSecureContext ? 'unsupportedHelp' : 'insecureHelp';
  const help = demo ? 'demoDescription' : !client.supported ? support
    : connecting ? 'connectHelp' : ready ? 'readyHelp' : state.link === 'error' ? 'errorHelp' : 'chooseHelp';
  text('link-help', t(help));
  text('guide-support', t(client.supported ? 'guideSupported' : support));
  text('demo-label', t(demo ? 'demoExit' : 'demo'));
  show('demo', !ready && !connecting);
  show('connect', client.supported && !ready && !demo);
  $('connect').disabled = connecting;
  text('connect-label', t(connecting ? 'connecting' : 'connect'));
  show('reconnect', client.supported && !ready && !connecting && !demo && client.hasRememberedDevice);
  show('disconnect', ready);
  $('refresh').disabled = !ready || state.refreshing || state.profileWriting;
  text('refresh-label', t(state.refreshing ? 'refreshing' : 'refreshHint'));
  text('charge-value', state.charging === null || (!ready && !demo) ? '—' : t(state.charging ? 'charging' : 'notCharging'));
  text('profile-value', ready || demo ? profileDisplay(state) : '—');
  show('profile-note', ready && !state.profile && Boolean(state.profileSlot));

  show('device-info', ready);
  text('model-value', state.model || '—');
  text('firmware-value', state.firmware || '—');
  text('software-value', state.software || '—');
  text('manufacturer-value', state.manufacturer || '—');
  show('software-row', Boolean(state.software));
  show('manufacturer-row', Boolean(state.manufacturer));

  show('vibrate', typeof client.setVibration === 'function' && ready);
  $('vibrate').disabled = !ready || state.vibrationBusy || state.profileWriting || (state.heating && state.vibration !== true);
  text('vibrate-name', t(state.vibration === true ? 'stopVibrate' : 'vibrate'));
  text('vibrate-label', state.vibrationBusy ? t('confirming')
    : state.vibration === true ? t('vibrating') : state.vibration === false ? t('vibrationStopped') : '');

  const notice = !demo && (state.error || lastActionFailed);
  show('notice', Boolean(notice));
  $('notice').toggleAttribute('data-error', state.link === 'error' || lastActionFailed);
  if (notice) text('notice', english ? t('errorHelp') : state.error || t('errorHelp'));
}

function chosenCustomProfile() {
  return customProfile($('custom-base').value, $('custom-temperature').valueAsNumber, $('custom-duration').valueAsNumber);
}

function durationLabel(seconds) {
  return english ? `${seconds} s` : `${seconds} 秒`;
}

function heatGate(state) {
  if (demo) return 'heatDemo';
  if (!client.supported) return globalThis.isSecureContext ? 'unsupportedHelp' : 'insecureHelp';
  if (state.link !== 'ready') return 'heatConnect';
  if (state.profileWriting) {
    const progress = state.profileProgress;
    return !progress ? 'heatCalibration' : progress.sent < progress.total ? 'heatWrite' : 'heatReadback';
  }
  if (state.charging === true) return 'heatUnplug';
  if (state.heating || state.deviceStatus !== 0) return 'heatWaitIdle';
  if (state.charging === null) return 'heatChargeUnknown';
  return state.canWriteProfile ? 'heatReady' : 'heatWait';
}

function renderHeatCurve(profile) {
  show('heat-curve', Boolean(profile?.steps.length));
  const key = profile ? JSON.stringify([profile.steps, english]) : null;
  if (key === shownHeatCurve) return;
  shownHeatCurve = key;
  if (!profile?.steps.length) return;
  const canvas = $('heat-curve-chart');
  const context = canvas.getContext('2d');
  const duration = profile.steps.reduce((sum, step) => sum + step.duration, 0);
  const maximum = Math.max(...profile.steps.map(step => step.temperature));
  text('heat-curve-summary', english ? `Max ${maximum} °C · ${durationLabel(duration)}`
    : `最高设定 ${maximum} °C · 配方时长 ${durationLabel(duration)}`);
  if (!context) return;
  const left = 78, top = 14, right = canvas.width - 14, bottom = canvas.height - 42;
  const x = seconds => left + seconds / duration * (right - left);
  const y = temperature => bottom - (temperature - 200) / 130 * (bottom - top);
  context.clearRect(0, 0, canvas.width, canvas.height);
  context.font = '20px system-ui, sans-serif';
  context.textBaseline = 'middle';
  context.strokeStyle = '#39393d';
  context.fillStyle = '#a5a7aa';
  for (const temperature of [200, 240, 280, 320]) {
    const row = y(temperature);
    context.beginPath();
    context.moveTo(left, row);
    context.lineTo(right, row);
    context.stroke();
    context.fillText(`${temperature} °C`, 0, row);
  }
  context.fillText(durationLabel(0), left, bottom + 23);
  context.textAlign = 'right';
  context.fillText(durationLabel(duration), right, bottom + 23);
  context.textAlign = 'left';

  context.strokeStyle = '#dab574';
  context.lineWidth = 4;
  let start = 0;
  let previous = null;
  for (const { duration, temperature } of profile.steps) {
    const end = start + duration;
    if (temperature > 0) {
      context.beginPath();
      context.moveTo(x(start), y(previous ?? temperature));
      context.lineTo(x(start), y(temperature));
      context.lineTo(x(end), y(temperature));
      context.stroke();
      previous = temperature;
    } else {
      context.fillStyle = '#ffffff1c';
      context.fillRect(x(start), top, x(end) - x(start), bottom - top);
      previous = null;
    }
    start = end;
  }
}

function renderHeat() {
  const state = demo ? demoState : client.state;
  const ready = state.link === 'ready';
  const writing = state.profileWriting;
  const canWrite = ready && !demo && state.canWriteProfile && !writing;
  const draft = chosenCustomProfile();
  text('heat-current-profile', ready || demo ? profileDisplay(state) : '—');
  show('heat-slot-note', ready && !state.profile && Boolean(state.profileSlot));
  $('heat-refresh').disabled = !ready || state.refreshing || writing;
  for (const button of document.querySelectorAll('[data-heat-profile]')) {
    const id = button.dataset.heatProfile;
    button.setAttribute('aria-pressed', String(id === selectedHeatProfile));
  }

  $('apply-profile').disabled = !canWrite || !selectedHeatProfile;
  $('apply-custom').disabled = !canWrite || !draft;
  show('iqos-note', selectedHeatProfile === 'iqos' && !$('heat-custom').open);
  text('custom-temperature-value', `${$('custom-temperature').value} °C`);
  text('custom-duration-value', durationLabel($('custom-duration').valueAsNumber));
  text('heat-gate', t(heatGate(state)));
  const progress = state.profileProgress;
  show('heat-progress', Boolean(writing));
  if (writing && progress?.total > 0) {
    $('heat-progress').max = progress.total;
    $('heat-progress').value = progress.sent;
  } else {
    $('heat-progress').removeAttribute('value');
  }

  const outcome = !demo && !writing
    ? heatResults[state.profileResult] ?? (ready && heatRequestFailed ? 'heatSendFailed' : null)
    : null;
  show('heat-result', Boolean(outcome));
  $('heat-result').toggleAttribute('data-error', Boolean(outcome) && outcome !== 'heatConfirmed');
  if (outcome) text('heat-result', t(outcome));

  const chosen = $('heat-custom').open ? draft : HEAT_PROFILES.find(profile => profile.id === selectedHeatProfile);
  renderHeatCurve(chosen);
}

async function writeHeat(operation) {
  if (demo || !client.state.canWriteProfile || client.state.profileWriting) return;
  heatRequestFailed = false;
  try {
    const written = await operation();
    if (!written && !client.state.profileResult) heatRequestFailed = true;
  } catch {
    heatRequestFailed = true;
  }
  renderHeat();
}

function countFor(date) {
  const count = counts[dateKey(date)];
  return Number.isSafeInteger(count) && count >= 0 ? count : 0;
}

function renderUsage() {
  const today = new Date();
  const days = sampleCounts.map((sample, index) => {
    const date = localDate(today, index - 6);
    return { date, count: demo ? sample : countFor(date) };
  });
  const total = days.reduce((sum, item) => sum + item.count, 0);
  const key = [dateKey(today), demo, english, storageAccessible].join('/');
  if (key === usageDate && total === usageTotalShown) return;
  usageDate = key;
  usageTotalShown = total;
  text('week-total', new Intl.NumberFormat(locale()).format(total));
  show('usage-demo', demo);
  show('week-empty', total === 0);
  const source = demo ? t('demoDescription') : t('usageLocal');
  text('usage-source', !demo && !storageAccessible ? `${source} ${t('usageMemory')}` : source);
  text('footer', t(storageAccessible ? 'footer' : 'footerMemory'));

  const maxCount = Math.max(1, ...days.map(item => item.count));
  const shortDate = new Intl.DateTimeFormat(locale(), { month: 'numeric', day: 'numeric' });
  const longDate = new Intl.DateTimeFormat(locale(), { month: 'long', day: 'numeric', weekday: 'short' });
  $('week-chart').replaceChildren(...days.map(({ date, count }) => {
    const entry = document.createElement('div');
    const track = document.createElement('div');
    const bar = document.createElement('i');
    const label = document.createElement('span');
    entry.className = 'day-bar';
    track.className = 'bar-track';
    bar.className = 'bar';
    bar.style.setProperty('--bar-height', `${count / maxCount * 100}%`);
    label.className = 'chart-date';
    label.textContent = shortDate.format(date);
    track.append(bar);
    entry.append(track, label);
    return entry;
  }));
  $('day-list').replaceChildren(...days.reverse().map(({ date, count }) => {
    const row = document.createElement('li');
    const label = document.createElement('span');
    const value = document.createElement('strong');
    label.textContent = longDate.format(date);
    value.textContent = english ? `${count} ${count === 1 ? 'session' : 'sessions'}` : `${count} 次`;
    value.classList.toggle('zero', count === 0);
    row.append(label, value);
    return row;
  }));
}

function render() {
  renderDevice();
  renderHeat();
  renderUsage();
}

function navigate() {
  const name = location.hash.slice(1);
  const page = pages.includes(name) ? name : 'device';
  for (const panel of document.querySelectorAll('[data-page]')) panel.hidden = panel.dataset.page !== page;
  for (const tab of document.querySelectorAll('[data-tab]')) {
    if (tab.dataset.tab === page) tab.setAttribute('aria-current', 'page');
    else tab.removeAttribute('aria-current');
  }
  render();
}

function run(action) {
  lastActionFailed = false;
  action().catch(() => {
    lastActionFailed = true;
    render();
  });
}

function authorizeConnect(action) {
  if (accepted) run(action);
  else {
    pendingAction = action;
    $('consent-dialog').showModal();
  }
}

$('connect').addEventListener('click', () => authorizeConnect(() => client.connect()));
$('reconnect').addEventListener('click', () => authorizeConnect(() => client.reconnect()));
$('accept-connect').addEventListener('click', () => {
  if (!pendingAction) return;
  const action = pendingAction;
  pendingAction = null;
  accepted = true;
  writeStorage(key.consent, 'yes');
  $('consent-dialog').close();
  run(action);
});
$('consent-dialog').addEventListener('close', () => { pendingAction = null; });
$('disconnect').addEventListener('click', () => run(() => client.disconnect()));
$('refresh').addEventListener('click', () => run(() => client.refresh()));
$('heat-refresh').addEventListener('click', () => run(() => client.refresh()));
for (const input of [$('custom-temperature'), $('custom-duration')]) {
  const { min, max } = CUSTOM_LIMITS[input.id.slice('custom-'.length)];
  input.min = min;
  input.max = max;
}
for (const button of document.querySelectorAll('[data-heat-profile]')) {
  button.addEventListener('click', () => {
    selectedHeatProfile = button.dataset.heatProfile;
    $('heat-custom').open = false;
    renderHeat();
  });
}
$('apply-profile').addEventListener('click', () => writeHeat(() => client.applyProfile(selectedHeatProfile)));
$('heat-custom').addEventListener('toggle', renderHeat);
$('custom-profile').addEventListener('input', renderHeat);
$('custom-profile').addEventListener('submit', event => {
  event.preventDefault();
  const profile = chosenCustomProfile();
  if (!profile) return;
  writeHeat(() => client.applyCustom(
    profile.base, $('custom-temperature').valueAsNumber, $('custom-duration').valueAsNumber
  ));
});
$('vibrate').addEventListener('click', () => run(() => client.setVibration(client.state.vibration !== true)));
$('demo').addEventListener('click', () => {
  demo = !demo;
  preview = null;
  render();
});
$('pose-button').addEventListener('click', () => {
  preview = preview === null ? 'closed' : preview === 'closed' ? 'open' : preview === 'open' ? 'charging' : null;
  renderDevice();
});
$('colors').addEventListener('click', () => $('color-dialog').showModal());
$('color-list').addEventListener('click', event => {
  const option = event.target.closest('[data-color]');
  if (!option) return;
  color = colors.find(item => item[0] === option.dataset.color);
  writeStorage(key.color, color[0]);
  paintColors();
  $('color-dialog').close();
});
$('language').addEventListener('click', () => {
  english = !english;
  writeStorage(key.language, english ? 'en' : 'zh');
  localize();
});

client.addEventListener('statechange', render);
client.addEventListener('sessioncomplete', event => {
  const date = event.detail.date;
  counts[dateKey(date)] = countFor(date) + 1;
  writeStorage(key.usage, JSON.stringify(counts));
  renderUsage();
});
window.addEventListener('hashchange', () => {
  navigate();
  window.scrollTo(0, 0);
});
window.addEventListener('focus', renderUsage);
document.addEventListener('visibilitychange', () => {
  if (!document.hidden) renderUsage();
});
setInterval(renderUsage, 60_000);

localize();
navigate();
