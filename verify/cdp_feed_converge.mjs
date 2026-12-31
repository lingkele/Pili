const targets = await (await fetch(`http://127.0.0.1:${process.env.CDP_PORT || 9222}/json/list`)).json();
const page = targets.find(t => t.type === 'page');
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let seq = 0;
const pending = new Map();
const requests = [];
ws.addEventListener('message', e => {
  const m = JSON.parse(e.data);
  if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); }
  else if (m.method === 'Network.requestWillBeSent' && m.params.request.url.includes('/api/feed')) {
    requests.push(m.params.request.url.replace('http://127.0.0.1:4173', ''));
  }
});
const send = (method, params = {}) => new Promise(res => {
  const id = ++seq;
  pending.set(id, res);
  ws.send(JSON.stringify({ id, method, params }));
});
const ev = async expression => {
  const r = await send('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });
  if (r.result?.exceptionDetails) return { error: r.result.exceptionDetails.text };
  return r.result?.result?.value;
};
const sleep = ms => new Promise(r => setTimeout(r, ms));
await send('Runtime.enable');
await send('Network.enable');

const snap = () => ev(`(() => {
  const posts = [...document.querySelectorAll('#feedBody .post[data-post]')];
  const sc = document.querySelector('#feedScroll');
  return { count: posts.length, unique: new Set(posts.map(p => p.dataset.post)).size,
    foot: document.querySelector('#feedFoot')?.innerText?.trim(),
    scrollTop: Math.round(sc?.scrollTop||0), scrollHeight: Math.round(sc?.scrollHeight||0) };
})()`);

// 继续加载到收敛（最多到第 10 页）
let last = await snap();
const pageLog = [];
for (let i = 0; i < 7; i++) {
  if (!last.foot.includes('加载更多动态')) break;
  await ev(`(() => { const sc = document.querySelector('#feedScroll'); if (sc) sc.scrollTop = sc.scrollHeight; document.querySelector('#feedFoot [data-more]')?.click(); })()`);
  await sleep(2400);
  const now = await snap();
  pageLog.push({ count: now.count, unique: now.unique, foot: now.foot, scrollTop: now.scrollTop });
  if (now.count === last.count) break;
  last = now;
}
console.log('=== convergence ===');
console.log(JSON.stringify(pageLog, null, 2));
console.log('total /api/feed requests:', requests.length);

// 分区切换：视频，验证事件只绑一次（点赞按钮点一次 +1 且 class on）
console.log('=== tab switch: 视频 ===');
await ev(`(() => { document.querySelector('#feedPills [data-feed="video"]')?.click(); })()`);
await sleep(1200);
const like = await ev(`(() => {
  const b = document.querySelector('#feedBody [data-like-post]');
  if (!b) return { error: 'no like button' };
  const before = b.querySelector('.ln')?.innerText;
  b.click();
  return { before, after: b.querySelector('.ln')?.innerText, on: b.classList.contains('on'), attrCount: b.dataset.count };
})()`);
console.log(JSON.stringify({ cards: (await snap()).count, like }, null, 2));

// 切回全部，验证重置与恢复
console.log('=== tab switch: 全部 ===');
await ev(`document.querySelector('#feedPills [data-feed="all"]')?.click()`);
await sleep(1500);
console.log(JSON.stringify(await snap(), null, 2));
ws.close();
