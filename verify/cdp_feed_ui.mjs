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
  return {
    count: posts.length,
    unique: new Set(posts.map(p => p.dataset.post)).size,
    first: posts[0]?.dataset.post || null,
    last: posts[posts.length-1]?.dataset.post || null,
    foot: document.querySelector('#feedFoot')?.innerText?.trim(),
    scrollTop: sc?.scrollTop,
    scrollHeight: sc?.scrollHeight,
    clientHeight: sc?.clientHeight
  };
})()`);

console.log('=== initial ===');
console.log(JSON.stringify(await snap(), null, 2));

for (let i = 1; i <= 4; i++) {
  const before = await snap();
  // 滚到底部并点击「加载更多动态」
  await ev(`(() => { const sc = document.querySelector('#feedScroll'); if (sc) sc.scrollTop = sc.scrollHeight; const b = document.querySelector('#feedFoot [data-more]'); if (b) b.click(); return !!b; })()`);
  await sleep(220);
  const loading = await snap();
  await sleep(2600);
  const after = await snap();
  console.log(`=== page ${i} ===`);
  console.log(JSON.stringify({ before: before.count, loadingFoot: loading.foot, after: after.count, unique: after.unique,
    delta: after.count - before.count, scrollTop: [before.scrollTop, after.scrollTop], foot: after.foot }, null, 2));
  if (after.count === before.count) break;
}
console.log('=== /api/feed requests ===');
console.log(JSON.stringify(requests, null, 2));
ws.close();
