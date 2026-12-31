// 探测播放页点击/触摸手势的真实行为
const targets = await (await fetch(`http://127.0.0.1:${process.env.CDP_PORT || 9222}/json/list`)).json();
const page = targets.find(t => t.type === 'page');
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let seq = 0;
const pending = new Map();
const sleep = ms => new Promise(r => setTimeout(r, ms));
ws.addEventListener('message', e => {
  const m = JSON.parse(e.data);
  if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); }
});
const send = (method, params = {}) => new Promise(r => { const id = ++seq; pending.set(id, r); ws.send(JSON.stringify({ id, method, params })); });
const ev = async expr => (await send('Runtime.evaluate', { expression: expr, awaitPromise: true, returnByValue: true })).result?.result?.value;

await send('Runtime.enable');

const button = process.argv[2] || 'single';
const cx = Number(process.argv[3] || 0) || 540;
const cy = Number(process.argv[4] || 0) || 0;
const gap = Number(process.argv[5] || 0) || 0;

const before = await ev(`(() => {
  const st = document.querySelector('#pstage');
  const r = st?.getBoundingClientRect();
  const v = document.querySelector('#video');
  const q = s => { const el = document.querySelector(s); if (!el) return null; const b = el.getBoundingClientRect(); return { x: Math.round(b.x), y: Math.round(b.y), w: Math.round(b.width), h: Math.round(b.height) }; };
  return { screen: document.body.dataset.screen, hash: location.hash, dpr: devicePixelRatio,
    stage: r ? { x: r.x, y: r.y, w: r.width, h: r.height } : null,
    ptop: q('#ptop'), pbot: q('.pbot'), playBtn: q('#playBtn'), progress: q('.pprogress'), pstate: q('#pstateState'),
    chromeOff: st?.classList.contains('chrome-off'), paused: v?.paused, ct: v?.currentTime, dur: v?.duration,
    title: document.querySelector('.p-title')?.textContent?.slice(0, 30) };
})()`);
console.log('BEFORE', JSON.stringify(before));

const touch = (type, x, y) => send('Input.dispatchTouchEvent', {
  type,
  touchPoints: type === 'touchEnd' ? [] : [{ x, y, id: 1, radiusX: 1, radiusY: 1, force: 1 }],
});
const state = async tag => {
  const s = await ev(`(() => {
    const st = document.querySelector('#pstage'); const v = document.querySelector('#video');
    const fx = document.querySelector('#pfx');
    return { chromeOff: st?.classList.contains('chrome-off'), paused: v?.paused, ct: Number((v?.currentTime||0).toFixed(2)), fx: fx?.classList.contains('show') ? fx.textContent.trim().slice(0,10) : '', fxHtml: fx?.innerHTML?.length || 0 };
  })()`);
  console.log(tag, JSON.stringify(s));
};

const y = cy || Math.round(before.stage.y + before.stage.h * 0.5);
const x = cx || Math.round(before.stage.x + before.stage.w * 0.5);
const tap = async (ms = 50) => {
  await touch('touchStart', x, y);
  await sleep(ms);
  await touch('touchEnd', x, y);
};

if (button === 'single') {
  await tap();
  await state('t+40  ');
  await sleep(120); await state('t+160 ');
  await sleep(200); await state('t+360 ');
  await sleep(300); await state('t+660 ');
} else if (button === 'double') {
  await tap();
  await sleep(gap || 80);
  await tap();
  await state('after ');
  await sleep(400); await state('+400ms');
} else if (button === 'probe') {
  // 依次在不同位置单击，观察是否进入死区
  for (const [name, px, py] of [
    ['topbar-gap', before.stage.x + before.stage.w * 0.5, before.stage.y + 60],
    ['bottombar-gap', before.stage.x + before.stage.w * 0.5, before.pbot.y + before.pbot.h / 2],
    ['left-center', before.stage.x + before.stage.w * 0.2, before.stage.y + before.stage.h * 0.5],
  ]) {
    await touch('touchStart', px, py); await sleep(40); await touch('touchEnd', px, py);
    await sleep(450); console.log(name, JSON.stringify(await ev(`({chromeOff: document.querySelector('#pstage').classList.contains('chrome-off')})`)));
    await sleep(300);
  }
}
ws.close();
