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

async function api(cfg, path, opts = {}) {
  const res = await fetch(cfg.baseUrl.replace(/\/$/, '') + path, {
    ...opts,
    headers: { 'Content-Type': 'application/json', 'X-Spider-Secret': cfg.secret, ...(opts.headers || {}) },
  });
  const data = await res.json().catch(() => ({}));
  if (data.code !== 0) throw new Error(data.msg || ('HTTP ' + res.status));
  return data.data;
}

// 注入到孔网页面执行：抓 .info-top 的品相+价格，顺带抓书目元数据+封面
// ⚠️ 书目字段选择器为 best-effort，孔网改版/不同页面结构时需按实际 DOM 微调（价格选择器已验证）
function extractPricesInPage() {
  const cards = [...document.querySelectorAll('.info-top')];
  const prices = [];
  for (const el of cards) {
    const intp = el.querySelector('.price-int')?.textContent?.trim();
    if (!intp) continue;
    const flo = el.querySelector('.price-float')?.textContent?.trim() || '00';
    const p = parseFloat(intp.replace(/,/g, '') + '.' + flo);
    if (!Number.isNaN(p) && p > 0) prices.push(p);
  }

  // ---- 书目元数据（补全 book_catalog；抓到几个填几个）----
  const t = (sel) => document.querySelector(sel)?.textContent?.trim() || null;
  // 书名：书目头 → document.title 兜底（去掉《》与站点后缀）
  const title =
    t('.summary-title, .result-title, .book-title, .itemInfo-title, h1') ||
    ((document.title || '').split(/[-_|]/)[0].replace(/[《》]/g, '').trim() || null);
  // 头部信息块文本，正则抽 作者/出版社/出版时间/装帧/开本/页数/定价
  const info =
    document.querySelector('.summary-info, .book-info, .result-summary, .detail-info, .itemInfo')
      ?.textContent || document.body?.innerText?.slice(0, 1500) || '';
  const grab = (re) => { const m = info.match(re); return m ? m[1].trim() : null; };
  const pagesStr = grab(/页\s*数[：:]\s*([0-9]{1,5})/);
  const priceStr = grab(/定\s*价[：:]\s*([0-9]+(?:\.[0-9]{1,2})?)/);
  // 封面：书目封面图，退到任意 kongfz 图床大图
  const coverUrl =
    document.querySelector('.summary-img img, .book-img img, .cover img, .itemImg img, .result-cover img')?.src ||
    [...document.querySelectorAll('img')].map((i) => i.src).find((s) => /kongfz.*\/(book|cover|large)/i.test(s)) ||
    null;

  const book = {
    title,
    author: grab(/作\s*者[：:]\s*([^\n，,；;]{1,40})/),
    publisher: grab(/出版社[：:]\s*([^\n，,；;]{1,40})/),
    pubDate: grab(/出版(?:时间|年代|日期|年份)[：:]\s*([0-9]{4}[-年./]?[0-9]{0,2})/),
    binding: grab(/装\s*帧[：:]\s*([^\n，,；; ]{1,8})/),
    format: grab(/开\s*本[：:]\s*([^\n，,；; ]{1,10})/),
    pages: pagesStr ? parseInt(pagesStr, 10) : null,
    origPrice: priceStr ? parseFloat(priceStr) : null,
    coverUrl,
  };
  return { prices, count: prices.length, book };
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
    const [{ result } = {}] = await chrome.scripting.executeScript({
      target: { tabId: tab.id },
      func: extractPricesInPage,
    });
    return result || { prices: [], count: 0, book: null };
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
        const { prices, book } = await scrapeOne(isbn);
        await api(cfg, '/api/open/spider/report', {
          method: 'POST',
          body: JSON.stringify({ isbn13: isbn, prices, onSaleCount: null, ...(book || {}) }),
        });
        await log(`${isbn} 抓到 ${prices.length} 条价格${book?.title ? ' + 书目「' + book.title + '」' : ''}，已回填`);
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
