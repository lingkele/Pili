const targets = await (await fetch(`http://127.0.0.1:${process.env.CDP_PORT || 9222}/json/list`)).json();
const page = targets.find(t => t.type === 'page');
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let seq = 0; const pending = new Map();
ws.addEventListener('message', e => {
  const m = JSON.parse(e.data);
  if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); }
});
const send = (method, params = {}) => new Promise(res => { const id = ++seq; pending.set(id, res); ws.send(JSON.stringify({ id, method, params })); });
const ev = async expression => (await send('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true })).result?.result?.value;
const sleep = ms => new Promise(r => setTimeout(r, ms));
await send('Runtime.enable');

await ev(`location.hash = '#/search'`);
await sleep(1200);
console.log('=== search initial ===');
console.log(JSON.stringify(await ev(`(() => ({
  screen: document.body.dataset.screen,
  headHidden: getComputedStyle(document.querySelector('#s-search .search-head')).display,
  scrollPadTop: getComputedStyle(document.querySelector('#searchScroll')).paddingTop,
  hooks: [typeof window.__piliSearchInput, typeof window.__piliSearchSubmit],
  bodyText: document.querySelector('#searchBody')?.innerText.slice(0,120)
}))()`), null, 2));

await ev(`window.__piliSearchInput('机械臂')`);
await sleep(2200);
console.log('=== after input 机械臂 ===');
console.log(JSON.stringify(await ev(`(() => ({
  inputValue: document.querySelector('#searchInput')?.value,
  rows: document.querySelectorAll('#searchBody .result-row').length,
  count: document.querySelector('#searchBody .search-count')?.innerText,
  first: document.querySelector('#searchBody .result-row')?.innerText.slice(0,80)
}))()`), null, 2));

console.log('=== hot chip click ===');
await ev(`document.querySelector('#searchBody [data-try]')?.click()`);
await sleep(1800);
console.log(JSON.stringify(await ev(`(() => ({ inputValue: document.querySelector('#searchInput')?.value, rows: document.querySelectorAll('#searchBody .result-row').length }))()`), null, 2));

console.log('=== submit 关东煮 ===');
await ev(`window.__piliSearchSubmit('关东煮')`);
await sleep(1800);
console.log(JSON.stringify(await ev(`(() => ({ inputValue: document.querySelector('#searchInput')?.value, count: document.querySelector('#searchBody .search-count')?.innerText, rows: document.querySelectorAll('#searchBody .result-row').length }))()`), null, 2));

ws.close();
