// 验证清晰度面板与切换
const targets = await (await fetch(`http://127.0.0.1:${process.env.CDP_PORT || 9222}/json/list`)).json();
const page = targets.find(t => t.type === 'page');
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let seq = 0; const pending = new Map(); const reqs = [];
ws.addEventListener('message', e => {
  const m = JSON.parse(e.data);
  if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); return; }
  if (m.method === 'Network.requestWillBeSent' && /playurl/.test(m.params.request.url)) reqs.push(m.params.request.url.split('/api/')[1]);
});
const send = (method, params = {}) => new Promise(r => { const id = ++seq; pending.set(id, r); ws.send(JSON.stringify({ id, method, params })); });
const ev = async expr => (await send('Runtime.evaluate', { expression: expr, awaitPromise: true, returnByValue: true })).result?.result?.value;
const sleep = ms => new Promise(r => setTimeout(r, ms));
await send('Network.enable');

async function openVid(bv) {
  await ev(`location.hash = '#/video/${bv}'`);
  for (let i = 0; i < 20; i++) {
    await sleep(500);
    const st = await ev(`(()=>{const v=document.querySelector('#video');return {ready:v?.readyState,dur:v?.duration,title:document.querySelector('.p-title')?.textContent?.slice(0,16)}})()`);
    if (st.ready >= 3) return st;
  }
}
async function sheetState() {
  return await ev(`({items:[...document.querySelectorAll('#sheetRoot .sheet-item')].map(b=>({t:b.innerText.trim().slice(0,20),on:b.classList.contains('on')}))})`);
}
const vidState = async () => await ev(`(()=>{const v=document.querySelector('#video');return {t:+v.currentTime.toFixed(1),d:v.duration,paused:v.paused,src:(v.currentSrc||'').slice(-26),stage:document.querySelector('#pstageState')?.hidden?'hidden':document.querySelector('#pstageText')?.textContent}})()`);

const open = await openVid('BV1iQSTzsEC5');
console.log('open 720p-max video:', JSON.stringify(open));
await ev(`document.querySelector('#ptop [data-act="quality"]').click()`); await sleep(500);
console.log('sheet initial:', JSON.stringify(await sheetState()));
await ev(`document.querySelector('#sheetRoot .sheet-item[data-i="1"]').click()`); await sleep(2500);
console.log('after pick index1:', JSON.stringify(await sheetState()), JSON.stringify(await vidState()));
await ev(`document.querySelector('#ptop [data-act="quality"]').click()`); await sleep(500);
console.log('sheet reopened:', JSON.stringify(await sheetState()));
await ev(`document.querySelector('#sheetRoot .sheet-item[data-i="0"]').click()`); await sleep(2500);
console.log('after pick index0:', JSON.stringify(await vidState()));
await ev(`document.querySelector('#ptop [data-act="quality"]').click()`); await sleep(500);
console.log('sheet reopened2:', JSON.stringify(await sheetState()));
await ev(`document.querySelector('#sheetRoot .scrim')?.click()`);

const open2 = await openVid('BV1xx411c7mD');
console.log('open 1080p video:', JSON.stringify(open2));
await sleep(500);
await ev(`document.querySelector('#ptop [data-act="quality"]').click()`); await sleep(500);
console.log('sheet 1080p:', JSON.stringify(await sheetState()));
console.log('playurl reqs:', JSON.stringify(reqs));
ws.close();
