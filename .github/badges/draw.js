// Runs inside headless Chrome: draws every badge at twice its shown size.
const PALETTES = {
  // soft mint on deep teal
  sidra: {top: '#163540', bottom: '#0f2630', edge: '#9ddbd238', seal: ['#cdf3ec', '#7cc5bc'], ink: '#0e2a32',
          key: ['#cdeee9', '#a9ddd5'], keyText: '#0e2a32', value: '#16323d', text: '#f0faf9', muted: '#9fc3c4'},
  // night blue
  night: {top: '#172f47', bottom: '#102235', edge: '#a9d3ea33', seal: ['#d5ebf7', '#86b8d6'], ink: '#0f2438',
          key: ['#d3e8f4', '#b3d4e9'], keyText: '#0f2438', value: '#162e45', text: '#f2f8fc', muted: '#a3bed2'},
  // quiet and dark, with mint only in the lines and names
  quiet: {top: '#12232e', bottom: '#0d1b25', edge: '#9ddbd24d', seal: ['#1f4650', '#173540'], ink: '#b7ece4',
          key: ['#1c3c47', '#17323d'], keyText: '#b7ece4', value: '#0e1d27', text: '#f0faf9', muted: '#8fb2b6'},
};
const ICONS = {
  android: 'M4.5 17.5a7.5 7.5 0 0 1 15 0ZM8 6.5l1.7 3.8M16 6.5l-1.7 3.8M9 14.5h.01M15 14.5h.01',
  release: 'M3 12V4h8l10 10-8 8ZM7.5 8.5h.01',
  downloads: 'M12 3v12M7 10l5 5 5-5M5 20h14',
  signed: 'M12 3 5 6v6c0 4.5 3 7.5 7 9 4-1.5 7-4.5 7-9V6ZM9 12l2 2 4-4',
  website: 'M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM3 12h18M12 3c3 3 3 15 0 18-3-3-3-15 0-18',
  photos: 'M4 5h16v14H4ZM4 16l4.5-4.5 4 4 3-3L20 17M15.5 9.5h.01',
  obtainium: 'M12 2.5 20.5 7v10L12 21.5 3.5 17V7ZM12 7.5v8M8.5 12.3 12 16l3.5-3.7',
};
const GITHUB = 'M8 0C3.58 0 0 3.58 0 8c0 3.54 2.29 6.53 5.47 7.59.4.07.55-.17.55-.38 0-.19-.01-.82-.01-1.49-2.01.37-2.53-.49-2.69-.94-.09-.23-.48-.94-.82-1.13-.28-.15-.68-.52-.01-.53.63-.01 1.08.58 1.23.82.72 1.21 1.87.87 2.33.66.07-.52.28-.87.51-1.07-1.78-.2-3.64-.89-3.64-3.95 0-.87.31-1.59.82-2.15-.08-.2-.36-1.02.08-2.12 0 0 .67-.21 2.2.82.64-.18 1.32-.27 2-.27s1.36.09 2 .27c1.53-1.04 2.2-.82 2.2-.82.44 1.1.16 1.92.08 2.12.51.56.82 1.27.82 2.15 0 3.07-1.87 3.75-3.65 3.95.29.25.54.73.54 1.48 0 1.07-.01 1.93-.01 2.2 0 .21.15.46.55.38A8.013 8.013 0 0016 8c0-4.42-3.58-8-8-8z';
const WORDS = {
  en: {rtl: false, get: 'Get it on', direct: 'Download', android: 'Android TV', release: 'Release',
       downloads: 'Downloads', signed: 'Signed', website: 'Website', visit: 'Visit'},
  ar: {rtl: true, get: 'حمّله من', direct: 'تحميل مباشر', android: 'أندرويد TV', release: 'الإصدار',
       downloads: 'التحميلات', signed: 'موقّع', website: 'الموقع', visit: 'زيارة'},
};
const {sidra: M, night: N, quiet: Q} = PALETTES;
// a mix gives each badge its own colour; a plain palette colours them all alike
const MIXES = {
  // every piece wholly in one of the three, taking turns
  turns: {'get-apk': M, 'get-github': N, 'get-obtainium': Q,
          android: M, release: N, downloads: Q, signed: N, website: M},
  // one dark base for all, and the mint and blue taking turns on the seals and names
  accents: {'get-apk': {...Q, seal: M.seal, ink: M.ink}, 'get-github': {...Q, seal: N.seal, ink: N.ink},
            'get-obtainium': {...Q, seal: M.seal, ink: M.ink},
            android: {...Q, key: M.key, keyText: M.keyText}, release: {...Q, key: N.key, keyText: N.keyText},
            downloads: {...Q, key: M.key, keyText: M.keyText}, signed: {...Q, key: N.key, keyText: N.keyText},
            website: {...Q, key: M.key, keyText: M.keyText}},
};
let P = M;
function colour(name) {
  P = MIXES[DATA.palette] ? MIXES[DATA.palette][name] : PALETTES[DATA.palette] || M;
}
const SCALE = 2;
const probe = document.createElement('canvas').getContext('2d');

function measure(s, size) {
  probe.font = `700 ${size}px Cairo`;
  return probe.measureText(s).width;
}
function canvas(w, h) {
  const c = document.createElement('canvas');
  c.width = w * SCALE;
  c.height = h * SCALE;
  const g = c.getContext('2d');
  g.scale(SCALE, SCALE);
  g.textBaseline = 'alphabetic';
  return [c, g];
}
function fade(g, h, colours) {
  const f = g.createLinearGradient(0, 0, 0, h);
  f.addColorStop(0, colours[0]);
  f.addColorStop(1, colours[1]);
  return f;
}
function write(g, s, x, y, size, colour, align, rtl) {
  g.font = `700 ${size}px Cairo`;
  g.fillStyle = colour;
  g.textAlign = align;
  g.direction = rtl ? 'rtl' : 'ltr';
  g.fillText(s, x, y);
}
function icon(g, d, x, y, size, colour) {
  g.save();
  g.translate(x, y);
  g.scale(size / 24, size / 24);
  g.strokeStyle = colour;
  g.lineWidth = 2;
  g.lineCap = g.lineJoin = 'round';
  g.stroke(new Path2D(d));
  g.restore();
}

// a teal name and a dark value, rounded outside and nearly square where they meet
function split(name, label, value, rtl) {
  const h = 32, r = 16, soft = 6, gap = 3, size = 13.5;
  const lw = Math.ceil(measure(label, size) + 16 + 8 + 28);
  const vw = Math.ceil(measure(value, size) + 28);
  const [c, g] = canvas(lw + gap + vw, h);
  const lx = rtl ? vw + gap : 0, vx = rtl ? 0 : lw + gap;
  const radii = left => left ? [r, soft, soft, r] : [soft, r, r, soft];
  g.beginPath();
  g.roundRect(lx, 0, lw, h, radii(!rtl));
  g.fillStyle = fade(g, h, P.key);
  g.fill();
  g.beginPath();
  g.roundRect(vx + .5, .5, vw - 1, h - 1, radii(rtl));
  g.fillStyle = P.value;
  g.fill();
  g.strokeStyle = P.edge;
  g.stroke();
  const ix = rtl ? lx + lw - 14 - 16 : lx + 14;
  icon(g, ICONS[name], ix, 8, 16, P.keyText);
  const middle = rtl ? lx + 14 + (lw - 28 - 24) / 2 : lx + 14 + 24 + (lw - 28 - 24) / 2;
  write(g, label, middle, 21, size, P.keyText, 'center', rtl);
  write(g, value, vx + vw / 2, 21, size, P.text, 'center', false);
  return c.toDataURL();
}

// a pill with a scalloped seal and two lines
function store(mark, small, big, rtl) {
  const h = 58;
  const w = Math.ceil(Math.max(measure(small, 12), measure(big, 18), 96) + 8 + 46 + 12 + 30);
  const [c, g] = canvas(w, h);
  g.beginPath();
  g.roundRect(.5, .5, w - 1, h - 1, 29);
  g.fillStyle = fade(g, h, [P.top, P.bottom]);
  g.fill();
  g.strokeStyle = P.edge;
  g.stroke();
  const cx = rtl ? w - 29 : 29, cy = 29;
  g.beginPath();
  for (let i = 0; i <= 144; i++) {
    const a = 2 * Math.PI * i / 144, rr = 21 + 1.5 * Math.cos(10 * a);
    g[i ? 'lineTo' : 'moveTo'](cx + rr * Math.cos(a), cy + rr * Math.sin(a));
  }
  g.fillStyle = fade(g, h, P.seal);
  g.fill();
  if (mark === 'github') {
    g.save();
    g.translate(cx - 11.2, cy - 11.2);
    g.scale(1.4, 1.4);
    g.fillStyle = P.ink;
    g.fill(new Path2D(GITHUB));
    g.restore();
  } else if (mark === 'heart') {
    g.save();
    g.translate(cx - 12, cy - 12);
    g.fillStyle = '#e8606f';
    g.fill(new Path2D('M12 20.5C5.5 16 2.8 12.6 2.8 8.9 2.8 6.2 4.900 4.2 7.500 4.200c1.800 0 3.500 1 4.500 2.600 1-1.600 2.700-2.600 4.500-2.600 2.600 0 4.700 2 4.700 4.700 0 3.700-2.700 7.100-9.200 11.600Z'));
    g.restore();
  } else {
    icon(g, ICONS[mark], cx - 12, cy - 12, 24, P.ink);
  }
  const x = rtl ? w - 62 : 62, align = rtl ? 'right' : 'left';
  write(g, small, x, 25, 12, P.muted, align, rtl);
  write(g, big, x, 45, 18, P.text, align, false);
  return c.toDataURL();
}

// one half of the language switch, shaped like the two halves of a split badge
function half(word, left, on) {
  const w = 104, h = 32, r = 16, soft = 6;
  const [c, g] = canvas(w, h);
  // the space between the halves is drawn into the pictures, as the links touch
  const x = left ? 0 : 2, hw = left ? w - 1 : w - 2;
  g.beginPath();
  g.roundRect(x + .5, .5, hw - 1, h - 1, left ? [r, soft, soft, r] : [soft, r, r, soft]);
  g.fillStyle = on ? fade(g, h, M.key) : Q.value;
  g.fill();
  if (!on) {
    g.strokeStyle = Q.edge;
    g.stroke();
  }
  write(g, word, x + hw / 2, 21, 13.5, on ? M.keyText : Q.text, 'center', /[\u0600-\u06ff]/.test(word));
  return c.toDataURL();
}

document.fonts.load('700 14px Cairo', 'ابجد Sidra').then(() => {
  const out = {};
  for (const [lang, t] of Object.entries(WORDS)) {
    const rtl = t.rtl;
    colour('get-apk');
    out[`get-apk-${lang}`] = store('downloads', t.direct, 'APK', rtl);
    colour('get-github');
    out[`get-github-${lang}`] = store('github', t.get, 'GitHub', rtl);
    colour('get-obtainium');
    out[`get-obtainium-${lang}`] = store('obtainium', t.get, 'Obtainium', rtl);
    colour('android');
    out[`android-${lang}`] = split('android', t.android, '8.0+', rtl);
    colour('release');
    out[`release-${lang}`] = split('release', t.release, DATA.version, rtl);
    colour('downloads');
    out[`downloads-${lang}`] = split('downloads', t.downloads, DATA.downloads, rtl);
    colour('signed');
    out[`signed-${lang}`] = split('signed', t.signed, 'SHA-256', rtl);
    colour('website');
    out[`website-${lang}`] = split('website', t.website, t.visit, rtl);
  }
  P = {...Q, seal: M.seal, ink: M.ink};
  out['signature-en'] = store('heart', 'Made with love by', 'Tarek Sadek', false);
  out['signature-ar'] = store('heart', 'صُنع بكل حب بواسطة', 'طارق صادق', true);
  P = {...Q, seal: N.seal, ink: N.ink};
  out['screens-en'] = store('photos', 'See', 'Every screen', false);
  out['screens-ar'] = store('photos', 'شاهد', 'كل الصور', true);
  for (const on of [true, false]) {
    const state = on ? 'on' : 'off';
    out[`lang-en-${state}`] = half('English', true, on);
    out[`lang-ar-${state}`] = half('العربية', false, on);
  }
  document.getElementById('out').textContent = JSON.stringify(out);
});
