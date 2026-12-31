const targets = await (await fetch(`http://127.0.0.1:${process.env.CDP_PORT || 9222}/json/list`)).json();
const page = targets.find(t => t.type === 'page');
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let seq = 0; const pending = new Map(); const reqs = [];
ws.addEventListener('message', e => {
  const m = JSON.parse(e.data);
  if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); }
  else if (m.method === 'Network.requestWillBeSent' && m.params.request.url.includes('/api/feed')) reqs.push(m.params.request.url.replace('http://127.0.0.1:4173',''));
});
const send = (method, params = {}) => new Promise(res => { const id = ++seq; pending.set(id, res); ws.send(JSON.stringify({ id, method, params })); });
const ev = async expression => (await send('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true })).result?.result?.value;
const sleep = ms => new Promise(r => setTimeout(r, ms));
await send('Runtime.enable'); await send('Network.enable');

// 离开动态页再回来，触发重新加载并重置游标
await ev(`location.hash = '#/home'`); await sleep(700);
await ev(`location.hash = '#/feed'`); await sleep(1800);
const state = () => ev(`(() => ({
  cards: document.querySelectorAll('#feedBody .post[data-post]').length,
  foot: document.querySelector('#feedFoot')?.innerText?.trim(),
  scrollTop: Math.round(document.querySelector('#feedScroll')?.scrollTop||0)
}))()`);
console.log('reloaded:', JSON.stringify(await state()), 'requests:', reqs.length);
// 纯滚动到底（不点按钮）
await ev(`(() => { const sc = document.querySelector('#feedScroll'); sc.scrollTop = sc.scrollHeight; })()`);
await sleep(2600);
console.log('after pure scroll:', JSON.stringify(await state()), 'requests:', reqs.length, JSON.stringify(reqs));
ws.close();
