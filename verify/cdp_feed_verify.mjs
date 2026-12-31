const targets = await (await fetch(`http://127.0.0.1:${process.env.CDP_PORT || 9222}/json/list`)).json();
const page = targets.find(t => t.type === 'page');
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let seq = 0;
const pending = new Map();
const events = [];
ws.addEventListener('message', e => {
  const m = JSON.parse(e.data);
  if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); }
  else if (m.method) events.push(m);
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

console.log('=== /api/me raw ===');
console.log(JSON.stringify(await ev(`fetch('/api/me').then(r=>r.text()).then(t=>t.slice(0,500))`), null, 2));

console.log('=== initial feed state ===');
console.log(JSON.stringify(await ev(`(() => ({
  hash: location.hash,
  cards: document.querySelectorAll('#feedBody .fcard, #feedBody .vcard, #feedBody .card').length,
  foot: document.querySelector('#feedFoot')?.innerText?.trim(),
  scrollTop: document.querySelector('#feedScroll')?.scrollTop,
  scrollHeight: document.querySelector('#feedScroll')?.scrollHeight,
  clientHeight: document.querySelector('#feedScroll')?.clientHeight
}))()`), null, 2));

console.log('=== direct /api/feed chain ===');
console.log(JSON.stringify(await ev(`(async () => {
  const out = [];
  let offset = '';
  for (let i = 0; i < 4; i++) {
    const url = '/api/feed' + (offset ? '?offset=' + encodeURIComponent(offset) : '');
    const r = await fetch(url);
    const d = await r.json();
    const items = d.data?.items || d.data?.list || d.data || [];
    out.push({ step: i, url, status: r.status, code: d.code, hasMore: d.hasMore, offset: d.offset,
      keys: Object.keys(d), dataKeys: d.data && typeof d.data === 'object' ? Object.keys(d.data) : null,
      count: Array.isArray(items) ? items.length : null,
      firstId: Array.isArray(items) && items[0] ? (items[0].id || items[0].bvid || items[0].dyn_id) : null });
    if (d.hasMore === false || !d.offset || d.offset === offset) break;
    offset = d.offset;
  }
  return out;
})()`), null, 2));

ws.close();
