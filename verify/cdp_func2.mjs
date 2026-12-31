const targets = await (await fetch(`http://127.0.0.1:${process.env.CDP_PORT || 9222}/json/list`)).json();
const page = targets.find(t => t.type === 'page');
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let seq = 0; const pending = new Map(); const errs = [];
ws.addEventListener('message', e => {
  const m = JSON.parse(e.data);
  if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); }
  else if (m.method === 'Log.entryAdded' && m.params.entry.level === 'error') errs.push(m.params.entry.text);
});
const send = (method, params = {}) => new Promise(res => { const id = ++seq; pending.set(id, res); ws.send(JSON.stringify({ id, method, params })); });
const ev = async expression => {
  const r = await send('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });
  if (r.result?.exceptionDetails) return 'EXC: ' + JSON.stringify(r.result.exceptionDetails);
  return r.result?.result?.value;
};
const sleep = ms => new Promise(r => setTimeout(r, ms));
await send('Runtime.enable'); await send('Log.enable');

await ev('location.hash = "#/search"'); await sleep(800);
await ev(`(() => {
  const i = document.querySelector('#searchInput');
  i.value = '机械臂';
  i.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true }));
})()`);
await sleep(2500);
console.log('=== SEARCH ===');
console.log(await ev(`(() => ({
  hash: location.hash,
  body: document.querySelector('#searchBody')?.innerText.slice(0, 400).replace(/\\n+/g, ' | '),
  cards: document.querySelectorAll('#searchBody .vcard, #searchBody .scard, #searchBody .result').length
}))()`));
console.log('errors:', errs.slice(0, 8)); errs.length = 0;

await ev('location.hash = "#/me"'); await sleep(1000);
await ev(`document.querySelector('[data-act="login"]')?.click()`);
await sleep(2500);
console.log('=== LOGIN ===');
console.log(await ev(`(() => {
  const e = document.querySelector('.login-scrim');
  return e ? { text: e.innerText.slice(0, 250).replace(/\\n+/g, ' | '), canvas: !!e.querySelector('canvas') } : 'no sheet';
})()`));
console.log('errors:', errs.slice(0, 8));
ws.close();
