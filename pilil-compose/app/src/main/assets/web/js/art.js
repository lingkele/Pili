/* PiliL · 封面与头像的确定性绘制（无外链图片，离线可用） */

const PALETTES = {
  sand:   { s: ['#F4E6D1', '#E7CDAC', '#D8B183'], glow: ['#FFF6E6', '#F6DDBB'], arc: .5 },
  wine:   { s: ['#1A0A0E', '#4A1D1B', '#2A1012'], glow: ['#B4613C', '#E09A66'], arc: .26 },
  purple: { s: ['#1E1226', '#4A3156', '#170F1F'], glow: ['#8A6BA8', '#C6A7DA'], arc: .2 },
  sky:    { s: ['#EAF2FC', '#C6D9F1', '#9DB9DE'], glow: ['#FFFFFF', '#DCE9FA'], arc: .62 },
  teal:   { s: ['#082A27', '#0F4441', '#061817'], glow: ['#3E8D7F', '#B9A46B'], arc: .3 },
  slate:  { s: ['#20303C', '#3A4E5E', '#131E27'], glow: ['#6C8798', '#B9C7D1'], arc: .24 },
  sage:   { s: ['#E9F0E4', '#D2E0CB', '#AFC6A8'], glow: ['#FFFFFF', '#E3ECDC'], arc: .55 },
  blush:  { s: ['#FBE7ED', '#F3C9D5', '#E4A3B6'], glow: ['#FFFFFF', '#FBDDE5'], arc: .6 },
  deep:   { s: ['#0B1420', '#22344A', '#080E17'], glow: ['#4A6D8C', '#B7C8D6'], arc: .22 },
  mist:   { s: ['#F1F4F0', '#DEE7E0', '#C4D2C9'], glow: ['#FFFFFF', '#EAF0E9'], arc: .58 },
  maroon: { s: ['#2C1013', '#69302A', '#39181A'], glow: ['#C16A4C', '#E8A97E'], arc: .32 },
  olive:  { s: ['#F0EEDE', '#D9D8BE', '#B9B99B'], glow: ['#FFFFFF', '#EDEBD6'], arc: .5 },
  green:  { s: ['#26351F', '#455E36', '#18220F'], glow: ['#8FAE6A', '#D6D9A0'], arc: .28 },
  blue:   { s: ['#0E1B2E', '#1E3A5C', '#0A1220'], glow: ['#4F7DA8', '#CFE0ED'], arc: .24 },
};

const cache = new Map();
let grainTile = null;

function noiseTile() {
  if (grainTile) return grainTile;
  const c = document.createElement('canvas');
  c.width = c.height = 72;
  const x = c.getContext('2d');
  const d = x.createImageData(72, 72);
  for (let i = 0; i < d.data.length; i += 4) {
    const v = 110 + Math.random() * 90;
    d.data[i] = d.data[i + 1] = d.data[i + 2] = v;
    d.data[i + 3] = 16;
  }
  x.putImageData(d, 0, 0);
  grainTile = c;
  return c;
}

/* 设计稿的封面母题：一块柔焦底色 + 一两个有体积的「月亮」圆斑
   + 一条穿角而过的大圆弧 + 颗粒。全部按 seed 确定性生成。 */
export function coverArt(key, seed = 1) {
  const id = key + ':' + seed;
  if (cache.has(id)) return cache.get(id);
  const pal = PALETTES[key] || PALETTES.slate;
  const W = 512, H = 320;
  const c = document.createElement('canvas');
  c.width = W; c.height = H;
  const g = c.getContext('2d');
  const rnd = mulberry(seed * 7919 + key.length * 131);
  const r = (a, b) => a + (b - a) * rnd();

  // 1. 底色
  const base = g.createLinearGradient(0, 0, W * .95, H);
  base.addColorStop(0, pal.s[0]);
  base.addColorStop(.55, pal.s[1]);
  base.addColorStop(1, pal.s[2]);
  g.fillStyle = base;
  g.fillRect(0, 0, W, H);

  // 2. 大圆斑（柔焦的“星球”）
  const cx = r(.52, .82) * W, cy = r(.18, .52) * H, rad = r(.2, .33) * W;
  const blob = g.createRadialGradient(cx, cy, rad * .1, cx, cy, rad);
  blob.addColorStop(0, hexA(pal.glow[0], .78));
  blob.addColorStop(.42, hexA(pal.glow[1], .5));
  blob.addColorStop(.7, hexA(pal.glow[1], .16));
  blob.addColorStop(1, hexA(pal.glow[1], 0));
  g.fillStyle = blob;
  g.fillRect(0, 0, W, H);

  // 3. 第二枚暗斑，压出层次
  const dx = r(.02, .34) * W, dy = r(.55, 1.02) * H, drad = r(.22, .38) * W;
  const dark = g.createRadialGradient(dx, dy, drad * .15, dx, dy, drad);
  dark.addColorStop(0, hexA(pal.s[2], .7));
  dark.addColorStop(1, hexA(pal.s[2], 0));
  g.fillStyle = dark;
  g.fillRect(0, 0, W, H);

  // 4. 一条穿角的大圆弧
  g.save();
  g.strokeStyle = `rgba(255,255,255,${(0.07 + pal.arc * .55).toFixed(3)})`;
  g.lineWidth = 1.25;
  g.beginPath();
  g.arc(W * r(.95, 1.16), H * r(-.24, .02), W * r(.58, .72), 0, Math.PI * 2);
  g.stroke();
  g.restore();

  // 5. 可选第二条细弧
  if (seed % 3 === 0) {
    g.save();
    g.strokeStyle = 'rgba(255,255,255,.13)';
    g.lineWidth = 1.1;
    g.beginPath();
    g.arc(W * -.08, H * 1.05, W * .5, 0, Math.PI * 2);
    g.stroke();
    g.restore();
  }

  // 6. 颗粒
  const tile = noiseTile();
  g.globalAlpha = .55;
  for (let y = 0; y < H; y += 72) for (let x = 0; x < W; x += 72) g.drawImage(tile, x, y);
  g.globalAlpha = 1;

  // 7. 边缘暗角，让白色时长胶囊更好读
  const vg = g.createRadialGradient(W * .5, H * .45, W * .32, W * .5, H * .5, W * .82);
  vg.addColorStop(0, 'rgba(0,0,0,0)');
  vg.addColorStop(1, 'rgba(0,0,0,.22)');
  g.fillStyle = vg;
  g.fillRect(0, 0, W, H);

  const url = c.toDataURL('image/jpeg', .84);
  cache.set(id, url);
  return url;
}

/* 确定性随机数，保证同一 seed 每帧一致 */
function mulberry(a) {
  let t = a >>> 0 || 1;
  return function () {
    t += 0x6D2B79F5;
    let x = t;
    x = Math.imul(x ^ (x >>> 15), x | 1);
    x ^= x + Math.imul(x ^ (x >>> 7), x | 61);
    return ((x ^ (x >>> 14)) >>> 0) / 4294967296;
  };
}

export function avatarArt(key) {
  const pal = PALETTES[key] || PALETTES.sage;
  const S = 120;
  const c = document.createElement('canvas');
  c.width = c.height = S;
  const g = c.getContext('2d');
  const grad = g.createLinearGradient(0, 0, S, S);
  grad.addColorStop(0, pal.glow[0]);
  grad.addColorStop(.55, pal.s[1]);
  grad.addColorStop(1, pal.s[2]);
  g.fillStyle = grad;
  g.fillRect(0, 0, S, S);
  return c.toDataURL('image/jpeg', .8);
}

function hexA(hex, a) {
  const n = parseInt(hex.slice(1), 16);
  return `rgba(${(n >> 16) & 255},${(n >> 8) & 255},${n & 255},${a})`;
}

export const AVATAR_KIND = {
  '柴': { key: 'sage' },
  '盗': { key: 'maroon' },
  '影': { key: 'deep' },
  '何': { key: 'sand' },
  '绵': { key: 'olive' },
  '灶': { key: 'teal' },
};

/* 头像文字用底色最暗一档算对比：浅色系配深字、深色系配白字，
   避免「白字压浅色渐变」在深色模式下变成一块没有字母的空白圆 */
function avatarFg(key) {
  const pal = PALETTES[key] || PALETTES.sage;
  const n = parseInt(pal.s[2].slice(1), 16);
  const lum = (0.299 * ((n >> 16) & 255) + 0.587 * ((n >> 8) & 255) + 0.114 * (n & 255)) / 255;
  return lum > 0.6 ? 'rgba(26,32,24,.84)' : 'rgba(255,255,255,.94)';
}

export function avatarStyle(ch) {
  const k = AVATAR_KIND[ch] || { key: 'sage' };
  return `background-image:url(${avatarArt(k.key)});color:${k.fg || avatarFg(k.key)}`;
}