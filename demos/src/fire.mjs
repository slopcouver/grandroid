// The four fires of the website (site/src/fire.js), one after another through black as on the projector, with the crackle of a real fire.      node fire.mjs <folder> <out.mkv>
import { createRequire } from 'node:module';
import { readFileSync, mkdirSync } from 'node:fs';
import { spawn, execFileSync } from 'node:child_process';
import { once } from 'node:events';
const [, , dir, out] = process.argv, { chromium } = createRequire(import.meta.url)(process.env.PLAYWRIGHT), site = new URL('../../site/', import.meta.url), EACH = 5, FADE = .3; mkdirSync(dir, { recursive: true });
const b = await chromium.launch({ executablePath: '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome', headless: true, args: ['--use-angle=metal', '--force-color-profile=srgb'] }), page = await b.newPage();
page.on('pageerror', e => { console.error(e); process.exit(1); });
await page.setContent('<canvas width="1280" height="720"></canvas>'); await page.addScriptTag({ content: readFileSync(new URL('src/fire.js', site), 'utf8') });
const ff = spawn('ffmpeg', ['-v', 'error', '-y', '-f', 'image2pipe', '-c:v', 'png', '-r', '30', '-i', '-', '-c:v', 'libx264rgb', '-qp', '0', '-preset', 'ultrafast', '-threads', '3', out], { stdio: ['pipe', 'inherit', 'inherit'] });
await page.evaluate(() => { window.c = document.querySelector('canvas'); window.o = new OffscreenCanvas(1280, 720); window.g = o.getContext('2d'); });
for (let i = 0; i < EACH * 4 * 30; i++) {
  const t = i / 30, k = Math.floor(t / EACH), u = t - k * EACH, a = Math.min(1, k ? u / FADE : 1, (EACH - u) / FADE);      // the first one is lit already, so the still picture is not black
  const s = await page.evaluate(async ({ k, u, a }) => { if (window.k !== k) { window.f?.end(); const n = document.createElement('canvas'); n.width = 1280; n.height = 720; c = n; f = fireplace(c, k); window.k = k; } f.draw(k * 3 + u); g.globalAlpha = 1; g.fillStyle = '#000'; g.fillRect(0, 0, 1280, 720); g.globalAlpha = a; g.drawImage(c, 0, 0);
    const v = new Uint8Array(await (await o.convertToBlob({ type: 'image/png' })).arrayBuffer()); let s = ''; for (let i = 0; i < v.length; i += 8192) s += String.fromCharCode(...v.subarray(i, i + 8192)); return btoa(s); }, { k, u, a });
  if (!ff.stdin.write(Buffer.from(s, 'base64'))) await once(ff.stdin, 'drain');
}
ff.stdin.end(); const [code] = await once(ff, 'close'); if (code) process.exit(code);
execFileSync('ffmpeg', ['-v', 'error', '-y', '-ss', '3', '-i', new URL('public/media/crackle.m4a', site).pathname, '-t', String(EACH * 4), '-ar', '48000', dir + '/sound.wav']); console.log('fire: ' + EACH * 4 * 30 + ' pictures'); await b.close();
