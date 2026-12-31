const targets = await (await fetch(`http://127.0.0.1:${process.env.CDP_PORT || 9222}/json/list`)).json();
const page = targets.find(t => t.type === 'page');
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let seq = 0; const pending = new Map(); const errors = [];
ws.addEventListener('message', e => {
  const m = JSON.parse(e.data);
  if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); }
  else if (m.method === 'Log.entryAdded' && m.params.entry.level === 'error') errors.push(m.params.entry.text.slice(0, 160));
  else if (m.method === 'Runtime.exceptionThrown') errors.push((m.params.exceptionDetails?.text || '') + ' ' + (m.params.exceptionDetails?.exception?.description || '').slice(0, 140));
});
const send = (method, params = {}) => new Promise(res => { const id = ++seq; pending.set(id, res); ws.send(JSON.stringify({ id, method, params })); });
const ev = async expression => (await send('Runtime.evaluate', { expression, returnByValue: true })).result?.result?.value;
await send('Runtime.enable'); await send('Log.enable');
await new Promise(r => setTimeout(r, 800));
console.log(JSON.stringify(await ev(`(() => ({
  hash: location.hash,
  screen: document.body?.dataset.screen,
  homeCards: document.querySelectorAll('#homeGrid .vcard:not(.sk)').length,
  homeSk: document.querySelectorAll('#homeGrid .vcard.sk').length,
  homeText: (document.querySelector('#homeGrid')?.innerText||'').slice(0,120),
  foot: (document.querySelector('#homeFoot')?.innerText||'').trim(),
  ready: document.readyState
}))()`), null, 2));
console.log('errors:', JSON.stringify(errors.slice(0, 5)));
ws.close();
