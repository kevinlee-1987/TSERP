const DEFAULTS = {
  baseUrl: 'http://192.168.31.10:8080',
  secret: 'mock-spider-secret',
  batch: 5,
  delayMs: 2500,
  running: false,
};

const $ = (id) => document.getElementById(id);

async function load() {
  const c = { ...DEFAULTS, ...(await chrome.storage.local.get(DEFAULTS)) };
  $('baseUrl').value = c.baseUrl;
  $('secret').value = c.secret;
  $('batch').value = c.batch;
  $('delayMs').value = c.delayMs;
  renderRunning(c.running);
  renderLog();
}

function renderRunning(running) {
  $('dot').className = 'dot ' + (running ? 'on' : 'off');
  $('statusText').textContent = running ? '运行中（每分钟一批）' : '已停止';
  $('toggle').textContent = running ? '停止' : '开始';
  $('toggle').className = running ? 'danger' : 'primary';
}

async function renderLog() {
  const { spiderLog = [] } = await chrome.storage.local.get('spiderLog');
  $('log').textContent = spiderLog.join('\n') || '（暂无日志）';
}

$('save').onclick = async () => {
  await chrome.storage.local.set({
    baseUrl: $('baseUrl').value.trim(),
    secret: $('secret').value.trim(),
    batch: Math.max(1, Math.min(20, +$('batch').value || 5)),
    delayMs: Math.max(2000, +$('delayMs').value || 2500),
  });
  $('save').textContent = '已保存 ✓';
  setTimeout(() => ($('save').textContent = '保存配置'), 1200);
};

$('toggle').onclick = async () => {
  const { running = false } = await chrome.storage.local.get('running');
  await chrome.runtime.sendMessage({ type: running ? 'stop' : 'start' });
  renderRunning(!running);
  setTimeout(renderLog, 300);
};

$('once').onclick = async () => {
  await chrome.runtime.sendMessage({ type: 'scrapeNow' });
  setTimeout(renderLog, 500);
};

$('clear').onclick = async () => {
  await chrome.runtime.sendMessage({ type: 'clearLog' });
  renderLog();
};

// 打开时刷新日志，运行时每 2s 轮询
load();
setInterval(renderLog, 2000);
