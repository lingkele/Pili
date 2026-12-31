// 播放页点击手势验证：单击/双击/死区/进度条/按钮/长按/全屏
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

const results = [];
const check = (name, ok, detail) => { results.push({ name, ok: !!ok, detail }); console.log((ok ? 'PASS ' : 'FAIL ') + name + '  ' + JSON.stringify(detail)); };

const touch = (type, x, y) => send('Input.dispatchTouchEvent', {
  type, touchPoints: type === 'touchEnd' ? [] : [{ x, y, id: 1, radiusX: 1, radiusY: 1, force: 1 }],
});
const tap = async (x, y, ms = 40) => { await touch('touchStart', x, y); await sleep(ms); await touch('touchEnd', x, y); };
const calm = () => sleep(380); /* 避免上一击与下一击被当成双击 */
const drag = async (x1, y1, x2, y2, steps = 6, stepMs = 25) => {
  await touch('touchStart', x1, y1); await sleep(30);
  for (let i = 1; i <= steps; i++) {
    await touch('touchMove', x1 + (x2 - x1) * i / steps, y1 + (y2 - y1) * i / steps);
    await sleep(stepMs);
  }
  await touch('touchEnd', x2, y2);
};
const snap = () => ev(`(() => {
  const st = document.querySelector('#pstage'), v = document.querySelector('#video');
  const fx = document.querySelector('#pfx');
  const q = s => { const el = document.querySelector(s); if (!el) return null; const b = el.getBoundingClientRect(); return { x: b.x, y: b.y, w: b.width, h: b.height, cx: b.x + b.width / 2, cy: b.y + b.height / 2 }; };
  return {
    paused: v?.paused, ct: Number((v?.currentTime || 0).toFixed(2)), dur: Number((v?.duration || 0).toFixed(2)),
    rate: v?.playbackRate, chromeOff: st?.classList.contains('chrome-off'), full: st?.classList.contains('stage-full'),
    fxShow: fx?.classList.contains('show'), fxPause: !!fx?.innerHTML.includes('<rect'), fxPlay: !!fx?.innerHTML.includes('M8 5.6'),
    stage: q('#pstage'), ptop: q('#ptop'), pbot: q('.pbot'), playBtn: q('#playBtn'), ccBtn: q('#ccBtn'), speedBtn: q('#speedBtn'), qualBtn: q('[data-act="quality"]'),
    prog: q('.pprogress'), thumb: q('#pThumb'), ptime: q('.ptime'), thumbLeft: document.querySelector('#pThumb')?.style.left,
    scrub: document.querySelector('.pprogress')?.classList.contains('scrub'),
    tCur: document.querySelector('#tCur')?.textContent, tDur: document.querySelector('#tDur')?.textContent, bar: document.querySelector('#pBar')?.style.width,
    ghSeek: document.querySelector('#ghSeek')?.style.display, ghBoost: document.querySelector('#ghBoost')?.style.display,
    ccOff: document.querySelector('#ccBtn')?.classList.contains('off'), sheet: !!document.querySelector('.sheet-root .sheet'),
    stageState: !!document.querySelector('#pstageState')?.hidden,
  };
})()`);
const center = s => [s.stage.x + s.stage.w * 0.5, s.stage.y + s.stage.h * 0.5];
const ensurePlaying = async () => { let s = await snap(); if (s.paused) { await tap(s.playBtn.cx, s.playBtn.cy); await sleep(250); s = await snap(); } return s; };

/* 清理上次面板并重新载入播放页 */
await send('Page.enable');
await send('Page.reload');
await sleep(2500);
const hashNow = await ev('location.hash');
if (!/^#\/video\//.test(hashNow || '')) await ev(`location.hash = '#/video/BV1WvUYzMEWG'`);
let s = null;
for (let i = 0; i < 40; i++) { await sleep(500); s = await snap(); if (s && s.paused === false && s.dur > 60 && s.stageState === true) break; }
check('open playing', s && s.paused === false && s.dur > 60, { paused: s?.paused, dur: s?.dur, chromeOff: s?.chromeOff });
await calm();
if (s.chromeOff) { await tap(...center(s)); await sleep(80); s = await snap(); }

/* 1. 单击立即显隐（不等待） */
const [cx, cy] = center(s);
await tap(cx, cy); await sleep(25); s = await snap();
check('single tap hides chrome immediately (25ms)', s.chromeOff === true && s.paused === false, { chromeOff: s.chromeOff, paused: s.paused });
await calm();
await tap(cx, cy); await sleep(25); s = await snap();
check('single tap shows chrome immediately (25ms)', s.chromeOff === false && s.paused === false, { chromeOff: s.chromeOff, paused: s.paused });
await calm();

/* 2. 双击（90ms 间隔）暂停 → 显示控制条 + 暂停反馈 */
await tap(cx, cy); await sleep(90); await tap(cx, cy); await sleep(60); s = await snap();
check('double tap pauses', s.paused === true, { paused: s.paused, chromeOff: s.chromeOff, fxShow: s.fxShow, fxPause: s.fxPause });
check('pause keeps chrome visible', s.chromeOff === false && s.fxShow === true && s.fxPause === true, { chromeOff: s.chromeOff, fxShow: s.fxShow, fxPause: s.fxPause });

/* 3. 暂停态单击不会把控制条藏掉（每次单击间隔 > 双击窗口） */
await calm();
await tap(cx, cy); await sleep(60); s = await snap();
check('single tap while paused keeps chrome', s.chromeOff === false && s.paused === true, { chromeOff: s.chromeOff, paused: s.paused });
await calm();
await tap(cx, cy); await sleep(60); s = await snap();
check('second single tap while paused still visible', s.chromeOff === false && s.paused === true, { chromeOff: s.chromeOff, paused: s.paused });

/* 4. 双击（260ms 间隔，旧实现会误判为两次单击）继续播放 → 收起控制条 */
await calm();
await tap(cx, cy); await sleep(260); await tap(cx, cy); await sleep(80); s = await snap();
check('double tap with 260ms gap still toggles', s.paused === false, { paused: s.paused, chromeOff: s.chromeOff });
check('resume hides chrome', s.chromeOff === true, { chromeOff: s.chromeOff });
const ct1 = s.ct; await sleep(600); s = await snap();
check('playing after resume', s.paused === false && s.ct > ct1 + 0.2, { ct1, ct2: s.ct });
await calm();

/* 4b. B 站式进度条：顶栏贴安全顶部、底栏贴近画面底部、进度条嵌在控制行内且带小电视把手 */
const topGap = s.ptop.y - s.stage.y;
const botGap = (s.stage.y + s.stage.h) - (s.pbot.y + s.pbot.h);
check('top bar hugs safe top', topGap <= 14, { topGap });
check('bottom bar hugs bottom', botGap >= 10 && botGap <= 20, { botGap });
check('progress bar sits inside control row', s.prog.y >= s.pbot.y - 2 && s.prog.y + s.prog.h <= s.pbot.y + s.pbot.h + 2 && s.prog.w > 80,
  { prog: [Math.round(s.prog.y), Math.round(s.prog.w)], pbot: [Math.round(s.pbot.y), Math.round(s.pbot.h)] });
check('progress has a draggable TV thumb', !!s.thumb && s.thumb.w >= 14 && s.thumb.h >= 12, { thumb: s.thumb });
check('time is single-line cur/dur', s.ptime.h < 20 && /^\d{2}:\d{2}$/.test(s.tCur || '') && /^\d{2}:\d{2}$/.test(s.tDur || ''),
  { ptimeH: s.ptime.h, tCur: s.tCur, tDur: s.tDur });
check('thumb follows playback position', Math.abs(s.thumb.cx - (s.prog.x + s.ct / s.dur * s.prog.w)) < 6,
  { thumbX: Math.round(s.thumb.cx), expect: Math.round(s.prog.x + s.ct / s.dur * s.prog.w) });
await calm();

/* 5. 死区：顶栏空白 / 底栏空白 都能显隐控制条 */
const yTopGap = s.ptop.cy, xMid = s.stage.x + s.stage.w * 0.5;
await tap(xMid, yTopGap); await sleep(60); let a = await snap();
check('top-bar empty gap toggles chrome', a.chromeOff === false, { chromeOff: a.chromeOff });
await calm();
await tap(xMid, yTopGap); await sleep(60); a = await snap();
check('top-bar empty gap toggles back', a.chromeOff === true, { chromeOff: a.chromeOff });
await calm();
const yBotGap = s.pbot.cy, xBotGap = (s.ccBtn.x + s.ccBtn.w + s.speedBtn.x) / 2; /* CC 与倍速之间的行内空白 */
await tap(xBotGap, yBotGap); await sleep(60); a = await snap();
check('bottom-bar empty gap shows chrome', a.chromeOff === false, { chromeOff: a.chromeOff });
await calm();

/* 6. 底部按钮仍然只触发自己的动作 */
a = await snap();
await tap(a.ccBtn.cx, a.ccBtn.cy); await sleep(80); let b = await snap();
check('CC button toggles without hiding chrome', b.ccOff !== a.ccOff && b.chromeOff === false, { ccOff: [a.ccOff, b.ccOff], chromeOff: b.chromeOff });
await tap(b.ccBtn.cx, b.ccBtn.cy); await sleep(80);
b = await ensurePlaying();
await tap(b.playBtn.cx, b.playBtn.cy); await sleep(100); b = await snap();
check('play button pauses', b.paused === true, { paused: b.paused, chromeOff: b.chromeOff });
check('chrome visible while paused after playBtn', b.chromeOff === false, { chromeOff: b.chromeOff });
await tap(b.playBtn.cx, b.playBtn.cy); await sleep(200); b = await snap();
check('play button resumes', b.paused === false, { paused: b.paused });
await calm();

/* 7. 进度条点击：控制行内的细线，点 50% 位置跳转并让把手跟上 */
const dur = b.dur;
await tap(b.prog.x + b.prog.w * 0.5, b.prog.cy); await sleep(450); let c = await snap();
let pct = c.ct / dur;
check('progress tap at 50% seeks', Math.abs(pct - 0.5) < 0.04, { pct: Number(pct.toFixed(3)), ct: c.ct, dur, ghSeek: c.ghSeek });
check('progress hud closed after tap', c.ghSeek === 'none', { ghSeek: c.ghSeek });
check('thumb lands at 50%', Math.abs(c.thumb.cx - (c.prog.x + c.prog.w * 0.5)) < 6, { thumbX: Math.round(c.thumb.cx), mid: Math.round(c.prog.x + c.prog.w * 0.5) });

/* 8. 进度条拖动 20% → 70%：拖动中把手放大 + HUD 显示目标时间，松手落点正确 */
const py = c.prog.cy;
const px1 = c.prog.x + c.prog.w * 0.2, px2 = c.prog.x + c.prog.w * 0.7;
await touch('touchStart', px1, py); await sleep(60);
const hudStart = (await snap()).ghSeek;
for (let i = 1; i <= 6; i++) { await touch('touchMove', px1 + (px2 - px1) * i / 6, py); await sleep(30); }
await sleep(120); /* 等 WebView 处理完排队的 pointermove 再取样 */
const midProg = await snap();
await touch('touchEnd', px2, py); await sleep(450);
let d = await snap();
check('progress drag shows HUD while scrubbing', hudStart !== 'none' && midProg.ghSeek !== 'none', { hudStart, midHud: midProg.ghSeek });
check('progress thumb enlarges while scrubbing', midProg.thumb.w >= c.thumb.w + 3, { idle: c.thumb.w, scrubbing: midProg.thumb.w });
check('progress drag seeks to ~70%', Math.abs(d.ct / dur - 0.7) < 0.04, { pct: Number((d.ct / dur).toFixed(3)), ghSeek: d.ghSeek });
check('thumb lands at 70% after drag', Math.abs(d.thumb.cx - (d.prog.x + d.prog.w * 0.7)) < 6,
  { thumbX: Math.round(d.thumb.cx), expect: Math.round(d.prog.x + d.prog.w * 0.7) });
await calm();

/* 9. 控制行上方（画面空白）只显隐控制条、不触发跳转 */
const before = d.ct;
await tap(c.stage.x + c.stage.w * 0.5, c.pbot.y - 14); await sleep(100); d = await snap();
check('tap above progress strip does not seek', Math.abs(d.ct - before) < 3, { before, after: d.ct, chromeOff: d.chromeOff });
if (d.chromeOff) { await calm(); await tap(cx, cy); await sleep(60); }
await calm();

/* 10. 画面左右拖动 seek 依然可用（中心区域，含缓冲态遮罩不吞手势） */
const e0 = await snap();
await drag(e0.stage.x + e0.stage.w * 0.45, e0.stage.y + e0.stage.h * 0.5, e0.stage.x + e0.stage.w * 0.65, e0.stage.y + e0.stage.h * 0.5);
await sleep(400); const e1 = await snap();
check('horizontal swipe still seeks', Math.abs(e1.ct - e0.ct) > 2, { from: e0.ct, to: e1.ct, buffering: e0.stageState === false });

/* 11. 长按加速：隐藏控制条 → 长按 3x → 松手恢复倍速且控制条保持隐藏 */
await calm();
const e2 = await snap();
if (!e2.chromeOff) { await tap(cx, cy); await sleep(80); }
const e3 = await snap();
await touch('touchStart', cx, cy); await sleep(650); const e4 = await snap();
await touch('touchEnd', cx, cy); await sleep(150); const e5 = await snap();
check('long press boosts 3x while playing', e3.chromeOff === true && e4.rate !== 1 && e4.ghBoost === 'block', { beforeChromeOff: e3.chromeOff, rate: e4.rate, boost: e4.ghBoost });
check('long press release restores rate & chrome stays hidden', Math.abs(e5.rate - 1) < 0.01 && e5.chromeOff === true && e5.ghBoost === 'none', { rate: e5.rate, chromeOff: e5.chromeOff, boost: e5.ghBoost });

/* 12. 中央竖滑切换全屏 + 退出全屏按钮 */
await calm();
const v0 = await snap();
await drag(v0.stage.x + v0.stage.w * 0.5, v0.stage.y + v0.stage.h * 0.45, v0.stage.x + v0.stage.w * 0.5, v0.stage.y + v0.stage.h * 0.45 - 110);
await sleep(250); const v1 = await snap();
check('center vertical swipe enters fullscreen', v1.full === true, { full: v1.full });
if (v1.full) {
  const fullBotGap = (v1.stage.y + v1.stage.h) - (v1.pbot.y + v1.pbot.h);
  check('fullscreen bottom bar also hugs bottom', fullBotGap >= 10 && fullBotGap <= 20, { fullBotGap });
  check('fullscreen progress stays inside control row', v1.prog.y >= v1.pbot.y - 2 && v1.prog.w > 80, { progY: Math.round(v1.prog.y), progW: Math.round(v1.prog.w) });
  const ex = await ev(`(() => { const b = document.querySelector('#pstageExit').getBoundingClientRect(); return { x: b.x + b.width / 2, y: b.y + b.height / 2 }; })()`);
  await sleep(380); await tap(ex.x, ex.y); await sleep(250); const v2 = await snap();
  check('fullscreen exit button works', v2.full === false, { full: v2.full });
  if (v2.chromeOff) { await calm(); await tap(...center(v2)); await sleep(60); }
}

/* 13. 顶部清晰度按钮打开面板（按钮点击不被手势吞掉） */
await calm();
let q0 = await snap();
if (q0.chromeOff) { await tap(...center(q0)); await sleep(60); q0 = await snap(); }
await sleep(380);
await tap(q0.qualBtn.cx, q0.qualBtn.cy); await sleep(320); const q1 = await snap();
check('quality button opens sheet', q1.sheet === true, { sheet: q1.sheet });

const fails = results.filter(r => !r.ok);
console.log(`\nSUMMARY ${results.length - fails.length}/${results.length} passed`);
if (fails.length) console.log('FAILED:', fails.map(f => f.name).join(' | '));
ws.close();
process.exit(fails.length ? 1 : 0);
