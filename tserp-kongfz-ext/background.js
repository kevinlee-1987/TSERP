// TSERP 孔网抓价插件 — background service worker
// 流程：定时/手动 → 拉后端待抓 ISBN 队列 → 逐个开后台标签抓孔网搜索页 → 回填价格快照
// 限速：每个 ISBN 间隔 delayMs（默认 2500ms，QPS≤0.5），符合原设计约束。

const DEFAULTS = {
  baseUrl: 'http://192.168.31.10:8080',
  secret: 'mock-spider-secret',
  batch: 5,
  delayMs: 2500,
  running: false,
};

const ALARM = 'tserp-spider-tick';
let busy = false; // 内存重入锁（SW 可能被回收，仅尽力去重）

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function getCfg() {
  const c = await chrome.storage.local.get(DEFAULTS);
  return { ...DEFAULTS, ...c };
}

async function log(msg) {
  const ts = new Date().toLocaleTimeString('zh-CN');
  const { spiderLog = [] } = await chrome.storage.local.get('spiderLog');
  spiderLog.unshift(`[${ts}] ${msg}`);
  await chrome.storage.local.set({ spiderLog: spiderLog.slice(0, 80) });
}

// 扩展图标角标：掉线时打红「停」，正常/开始时清空——不打开 popup 也能一眼看到状态。
async function setBadge(text, color) {
  try {
    await chrome.action.setBadgeText({ text: text || '' });
    if (color) await chrome.action.setBadgeBackgroundColor({ color });
  } catch (e) { /* action 不可用忽略 */ }
}

// 检测到孔网未登录/人机验证：自动暂停（关定时器 + running=false），打角标 + 醒目日志。
async function pauseForLogin() {
  await chrome.storage.local.set({ running: false });
  await chrome.alarms.clear(ALARM);
  await setBadge('停', '#d33');
  await log('⚠ 检测到孔网未登录/人机验证，已自动暂停。请在孔网重新登录后，点「开始」继续。');
}

async function api(cfg, path, opts = {}) {
  const res = await fetch(cfg.baseUrl.replace(/\/$/, '') + path, {
    ...opts,
    headers: { 'Content-Type': 'application/json', 'X-Spider-Secret': cfg.secret, ...(opts.headers || {}) },
  });
  const data = await res.json().catch(() => ({}));
  if (data.code !== 0) throw new Error(data.msg || ('HTTP ' + res.status));
  return data.data;
}

// 注入到孔网**列表页**执行：抓 .info-top 的价格 + 第一个商品详情页链接。
// 列表页无干净书名（卖家营销标题），故书名不抓；作者/出版社/年等结构化字段去详情页抓（见 extractBookMeta）。
function extractPricesInPage() {
  // 登录/人机验证墙识别：账号掉线或被风控时，孔网跳登录域名/弹密码框/人机验证，
  // 此时页面无 .info-top、价格恒为空。识别出来让后台自动暂停，避免继续空跑。
  const loginWall =
    /login\.kongfz\.com/i.test(location.href) ||
    /\/login/i.test(location.pathname) ||
    !!document.querySelector('input[type="password"]') ||
    /(请登录|登录后查看|登录后可见|人机验证|滑动验证|安全验证|拖动滑块)/.test(document.body.innerText || '');

  const cards = [...document.querySelectorAll('.info-top')];
  const prices = [];
  for (const el of cards) {
    const intp = el.querySelector('.price-int')?.textContent?.trim();
    if (!intp) continue;
    const flo = el.querySelector('.price-float')?.textContent?.trim() || '00';
    const p = parseFloat(intp.replace(/,/g, '') + '.' + flo);
    if (!Number.isNaN(p) && p > 0) prices.push(p);
  }
  // 第一个商品详情页链接 book.kongfz.com/<书摊>/<商品>/
  const a = [...document.querySelectorAll('a[href]')].find((x) => /\/\/book\.kongfz\.com\/\d+\/\d+\/?$/.test(x.href));
  return { prices, count: prices.length, detailUrl: a ? a.href : null, loginWall };
}

// 注入到孔网**图书详情页**执行：正文文本正则抽 作者/出版社/出版时间/装帧/开本（详情页这些是「标签：值」干净格式）。
// 书名不抓（详情页也只有卖家营销标题），留给收书/入库时操作员确认。
function extractBookMeta() {
  const body = document.body.innerText || '';
  const grab = (label) => {
    const m = body.match(new RegExp(label + '[：:]\\s*([^\\n]{0,50})'));
    return m ? m[1].replace(/\s+/g, ' ').trim() : null;
  };
  let author = grab('作者');
  if (author) {
    // "[清] 曹雪芹 著 ； 高鹗 著" → "[清]曹雪芹；高鹗"
    author = author.replace(/著/g, '').replace(/\s+/g, '').replace(/[；;、]+$/, '').trim() || null;
  }
  return {
    author,
    publisher: grab('出版社'),
    pubDate: grab('出版时间'),
    binding: grab('装帧'),
    format: grab('开本'),
  };
}

function waitForComplete(tabId, timeoutMs) {
  return new Promise((resolve) => {
    const timer = setTimeout(() => { cleanup(); resolve(false); }, timeoutMs);
    function listener(id, info) {
      if (id === tabId && info.status === 'complete') { cleanup(); resolve(true); }
    }
    function cleanup() { clearTimeout(timer); chrome.tabs.onUpdated.removeListener(listener); }
    chrome.tabs.onUpdated.addListener(listener);
  });
}

async function scrapeOne(isbn) {
  const url = `https://search.kongfz.com/product_result/?key=${encodeURIComponent(isbn)}`;
  const tab = await chrome.tabs.create({ url, active: false });
  try {
    await waitForComplete(tab.id, 15000);
    await sleep(1800); // 等 Vue 渲染列表
    const [{ result: r1 } = {}] = await chrome.scripting.executeScript({
      target: { tabId: tab.id },
      func: extractPricesInPage,
    });
    const prices = r1?.prices || [];
    // 登录/验证墙：立即返回，交给 runBatch 暂停（不进详情页、不回填）
    if (r1?.loginWall) return { prices: [], book: null, loginWall: true };
    // 顺带进一个详情页抓 作者/出版社/年（详情页干净）；失败不影响价格
    let book = null;
    if (r1?.detailUrl) {
      try {
        await chrome.tabs.update(tab.id, { url: r1.detailUrl });
        await waitForComplete(tab.id, 15000);
        await sleep(1200);
        const [{ result: r2 } = {}] = await chrome.scripting.executeScript({
          target: { tabId: tab.id },
          func: extractBookMeta,
        });
        book = r2 || null;
      } catch (e) {
        // 详情页抓取失败：只回价格
      }
    }
    return { prices, book, loginWall: false };
  } finally {
    chrome.tabs.remove(tab.id).catch(() => {});
  }
}

async function runBatch(manual = false) {
  if (busy) return;
  const cfg = await getCfg();
  if (!manual && !cfg.running) return;
  busy = true;
  try {
    const isbns = await api(cfg, `/api/open/spider/next?max=${cfg.batch}`);
    if (!isbns || isbns.length === 0) {
      if (manual) await log('队列为空');
      return;
    }
    await log(`拉到 ${isbns.length} 个待抓 ISBN`);
    for (const isbn of isbns) {
      try {
        const { prices, book, loginWall } = await scrapeOne(isbn);
        if (loginWall) { await pauseForLogin(); return; }
        await api(cfg, '/api/open/spider/report', {
          method: 'POST',
          // 书名不发（列表/详情页都只有卖家营销标题，留给收书确认）；作者/出版社/年从详情页抓
          body: JSON.stringify({ isbn13: isbn, prices, onSaleCount: null, ...(book || {}) }),
        });
        await log(`${isbn} 价${prices.length}条${book?.publisher ? ' + ' + book.publisher : ''}，已回填`);
      } catch (e) {
        await log(`${isbn} 失败: ${e.message}`);
      }
      await sleep(cfg.delayMs);
    }
  } catch (e) {
    await log(`拉队列失败: ${e.message}（检查后端地址/密钥/网络）`);
  } finally {
    busy = false;
  }
}

chrome.alarms.onAlarm.addListener((a) => { if (a.name === ALARM) runBatch(false); });

chrome.runtime.onMessage.addListener((msg, _sender, sendResponse) => {
  (async () => {
    if (msg.type === 'start') {
      await chrome.storage.local.set({ running: true });
      await setBadge('', null); // 清掉上次的「停」角标
      await chrome.alarms.create(ALARM, { periodInMinutes: 1 });
      await log('已开始（每分钟一批）');
      runBatch(false);
    } else if (msg.type === 'stop') {
      await chrome.storage.local.set({ running: false });
      await chrome.alarms.clear(ALARM);
      await log('已停止');
    } else if (msg.type === 'scrapeNow') {
      await log('手动抓一批…');
      runBatch(true);
    } else if (msg.type === 'clearLog') {
      await chrome.storage.local.set({ spiderLog: [] });
    }
    sendResponse({ ok: true });
  })();
  return true; // async
});
