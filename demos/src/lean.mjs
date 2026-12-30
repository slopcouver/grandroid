// Records Lean, our first game, from its own page (wii/lean.html): a made-up person steps on the board and leans toward the gold ball.
// The page's clock is ours, so every picture is 1/30 s after the last and the sound is made in step.      node lean.mjs <folder> <out.mkv>
import { createServer } from 'node:http';
import { createRequire } from 'node:module';
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { spawn } from 'node:child_process';
import { once } from 'node:events';
const [, , dir, out] = process.argv, { chromium } = createRequire(import.meta.url)(process.env.PLAYWRIGHT), wii = new URL('../../wii/', import.meta.url), LONG = 13, BEFORE = .9; mkdirSync(dir, { recursive: true });
const server = createServer((q, r) => { const f = q.url.startsWith('/lean.mjs') ? 'lean.mjs' : 'lean.html'; r.writeHead(200, { 'content-type': f.endsWith('mjs') ? 'text/javascript' : 'text/html' }); r.end(readFileSync(new URL(f, wii))); }).listen(0, '127.0.0.1');
await once(server, 'listening');
const b = await chromium.launch({ executablePath: '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome', headless: true, args: ['--force-color-profile=srgb'] }), page = await b.newPage({ viewport: { width: 1280, height: 720 } });
page.on('pageerror', e => { console.error(e); process.exit(1); });
await page.addInitScript(({ LONG }) => {
  let now = 0, next = [], seed = 11; window.go = ms => { now += ms; const l = next; next = []; for (const f of l) f(now); };
  performance.now = () => now; window.requestAnimationFrame = f => next.push(f); Math.random = () => (seed = seed * 16807 % 2147483647) / 2147483647;
  try { localStorage.numbers = 'off'; } catch { }
  const off = new OfflineAudioContext(1, 48000 * LONG, 48000); window.from = null; Object.defineProperty(off, 'currentTime', { get: () => window.from === null ? 0 : (now - window.from) / 1000 }); off.resume = async () => { }; window.AudioContext = function () { return off; }; window.off = off;
}, { LONG });
await page.goto(`http://127.0.0.1:${server.address().port}/?native`); await page.waitForFunction(() => math);
await page.evaluate(() => {
  // Leans like a person: sees the ball a little late, eases over, and lets off before reaching it. Weights are made up.
  const at = { x: 0, y: 0, vx: 0, vy: 0 }, seen = []; let T = 0;
  window.tick = stood => {
    T += 1 / 60; let wx = 0, wy = 0; seen.push({ ...t }); const g = seen[Math.max(0, seen.length - 14)];
    if (play && g) { const dx = (g.x - b.x) * 1280 - b.vx * .22, dy = (g.y - b.y) * 720 - b.vy * .22, d = Math.hypot(dx, dy) || 1, k = Math.min(1, d / 150) * .62; wx = dx / d * k / 4.5 + .025 * Math.sign(dx); wy = -(dy / d * k / 2.6 + .025 * Math.sign(dy)); }
    at.vx += (90 * (wx - at.x) - 17 * at.vx) / 60; at.x += at.vx / 60; at.vy += (90 * (wy - at.y) - 17 * at.vy) / 60; at.y += at.vy / 60;
    const x = at.x + .004 * Math.sin(T * 2.3), y = at.y + .005 * Math.sin(T * 1.7 + 1), q = stood ? 15 : 0, c = (r, f) => q * (1 + r * x + f * y);
    window.feed({ src: 'board', board: { tr: c(1, 1), br: c(1, -1), tl: c(-1, 1), bl: c(-1, -1) } }); window.go(1000 / 60);
  };
  for (let i = 0; i < 90; i++) window.tick(false); for (let i = 0; !cal; i++) window.tick(true);
});
const ff = spawn('ffmpeg', ['-v', 'error', '-y', '-f', 'image2pipe', '-c:v', 'png', '-r', '30', '-i', '-', '-c:v', 'libx264rgb', '-qp', '0', '-preset', 'ultrafast', '-threads', '3', out], { stdio: ['pipe', 'inherit', 'inherit'] });
await page.evaluate(B => { while (cal && cal.until - performance.now() > B * 1000) window.tick(true); window.from = performance.now(); }, BEFORE);
for (let i = 0; i < LONG * 30; i++) { const s = await page.screenshot({ type: 'png' }); if (!ff.stdin.write(s)) await once(ff.stdin, 'drain'); await page.evaluate(() => { tick(true); tick(true); }); }
ff.stdin.end(); const [code] = await once(ff, 'close'); if (code) process.exit(code);
const s = Buffer.from(await page.evaluate(async () => { const a = (await off.startRendering()).getChannelData(0), b = new Uint8Array(new Int16Array(a.map(v => v * 32767)).buffer); let s = ''; for (let i = 0; i < b.length; i += 8192) s += String.fromCharCode(...b.subarray(i, i + 8192)); return btoa(s); }), 'base64'), h = Buffer.alloc(44);
h.write('RIFF'); h.writeUInt32LE(36 + s.length, 4); h.write('WAVEfmt ', 8); h.writeUInt32LE(16, 16); h.writeUInt16LE(1, 20); h.writeUInt16LE(1, 22); h.writeUInt32LE(48000, 24); h.writeUInt32LE(96000, 28); h.writeUInt16LE(2, 32); h.writeUInt16LE(16, 34); h.write('data', 36); h.writeUInt32LE(s.length, 40); writeFileSync(dir + '/sound.wav', Buffer.concat([h, s]));
console.log('lean: ' + LONG * 30 + ' pictures, reached ' + await page.evaluate(() => score)); await b.close(); server.close();
