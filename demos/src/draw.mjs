// Turns what Demo.java wrote into a video: draws each picture with the game's own shaders, the way Stage.java does on the projector
// (854x480, then stretched to 1280x720), lays the words on top, and hands the finished picture to ffmpeg without loss.
//   node draw.mjs <folder from Demo.java> <out.mkv>          or  node draw.mjs <folder> <folder for stills> 0 30 60   to look at a few
import { createServer } from 'node:http';
import { createRequire } from 'node:module';
import { readFileSync, writeFileSync, openSync, readSync, closeSync, statSync } from 'node:fs';
import { spawn, execFileSync } from 'node:child_process';
import { once } from 'node:events';

const [, , dir, out, ...some] = process.argv, { chromium } = createRequire(import.meta.url)(process.env.PLAYWRIGHT);
const scene = JSON.parse(readFileSync(dir + '/scene.json')), words = readFileSync(dir + '/words.txt', 'utf8').trim().split('\n');
// Where each picture begins in frames.bin
const file = openSync(dir + '/frames.bin'), end = statSync(dir + '/frames.bin').size, at = [], four = Buffer.alloc(4);
for (let p = 0; p < end;) { readSync(file, four, 0, 4, p); at.push([p, four.readInt32LE()]); p += four.readInt32LE(); }
if (at.length !== words.length) throw new Error(`${at.length} pictures, words for ${words.length}`);
const only = some.map(Number), list = only.length ? only : at.map((_, i) => i);

const ff = only.length ? null : spawn('ffmpeg', ['-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgba', '-s', '1280x720', '-r', '30', '-i', '-', '-c:v', 'libx264rgb', '-qp', '0', '-preset', 'ultrafast', '-threads', '3', out], { stdio: ['pipe', 'inherit', 'inherit'] });
const send = (r, b, t = 'application/octet-stream') => { r.writeHead(200, { 'content-type': t }); r.end(b); };
const server = createServer(async (q, r) => {
  const [, what, n] = q.url.split('/');
  if (q.method === 'POST') {
    const b = []; for await (const c of q) b.push(c); const all = Buffer.concat(b);
    if (all.length !== 1280 * 720 * 4) throw new Error('picture of ' + all.length + ' bytes');
    if (ff) { if (!ff.stdin.write(all)) await once(ff.stdin, 'drain'); }
    else execFileSync('ffmpeg', ['-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgba', '-s', '1280x720', '-i', '-', `${out}/${String(n).padStart(4, '0')}.png`], { input: all });
    return send(r, '');
  }
  if (what === 'frame') { const [p, l] = at[n], b = Buffer.alloc(l); readSync(file, b, 0, l, p); return send(r, b); }
  if (what === 'words') return send(r, readFileSync(`${dir}/words-${n}.png`), 'image/png');
  if (what === 'points' || what === 'corners') return send(r, readFileSync(`${dir}/${what}.bin`));
  send(r, '<!doctype html><body style="margin:0;background:#000">', 'text/html');
}).listen(0, '127.0.0.1');
await once(server, 'listening');

const b = await chromium.launch({ executablePath: '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome', headless: true, args: ['--use-angle=metal', '--force-color-profile=srgb'] }), page = await b.newPage();
page.on('pageerror', e => { console.error(e); process.exit(1); });
await page.goto(`http://127.0.0.1:${server.address().port}/`);
const told = await page.evaluate(async ({ scene, words, list }) => {
  const W = 854, H = 480, bytes = async u => (await fetch(u)).arrayBuffer(), small = new OffscreenCanvas(W, H), gl = small.getContext('webgl2', { preserveDrawingBuffer: true, antialias: false, alpha: false }), bad = [];
  const N = ['top', 'hor', 'key', 'skyl', 'gnd', 'haze', 'sunc', 'sun'], I = [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1], S = scene.shaders;
  const prog = (v, f) => { const q = gl.createProgram(); [[gl.VERTEX_SHADER, v], [gl.FRAGMENT_SHADER, f]].forEach(([t, s]) => { const h = gl.createShader(t); gl.shaderSource(h, s); gl.compileShader(h); if (!gl.getShaderParameter(h, gl.COMPILE_STATUS)) bad.push(gl.getShaderInfoLog(h)); gl.attachShader(q, h); }); gl.linkProgram(q); if (!gl.getProgramParameter(q, gl.LINK_STATUS)) bad.push(gl.getProgramInfoLog(q)); return q; };
  const object = prog(S.ov, S.of), water = scene.water < 0 ? null : prog(S.ov, S.wf), sky = prog(S.fv, S.sf), glow = prog(S.ov, S.gf), effect = prog(S.fv, S.ef), U = (q, n) => gl.getUniformLocation(q, n);
  const buf = (t, a) => { const x = gl.createBuffer(); gl.bindBuffer(t, x); gl.bufferData(t, a, gl.STATIC_DRAW); return x; };
  const points = buf(gl.ARRAY_BUFFER, await bytes('/points')); buf(gl.ELEMENT_ARRAY_BUFFER, await bytes('/corners')); const moving = gl.createBuffer(); [0, 1, 2].forEach(i => gl.enableVertexAttribArray(i));
  const shape = x => { gl.bindBuffer(gl.ARRAY_BUFFER, x); gl.vertexAttribPointer(0, 3, gl.FLOAT, false, 40, 0); gl.vertexAttribPointer(1, 3, gl.FLOAT, false, 40, 12); gl.vertexAttribPointer(2, 4, gl.FLOAT, false, 40, 24); };
  const picture = gl.createTexture(), frame = gl.createFramebuffer(), depth = gl.createRenderbuffer(); gl.bindTexture(gl.TEXTURE_2D, picture); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA8, W, H, 0, gl.RGBA, gl.UNSIGNED_BYTE, null);
  [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER].forEach(k => gl.texParameteri(gl.TEXTURE_2D, k, gl.LINEAR)); [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T].forEach(k => gl.texParameteri(gl.TEXTURE_2D, k, gl.CLAMP_TO_EDGE));
  gl.bindRenderbuffer(gl.RENDERBUFFER, depth); gl.renderbufferStorage(gl.RENDERBUFFER, gl.DEPTH_COMPONENT16, W, H); gl.bindFramebuffer(gl.FRAMEBUFFER, frame); gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, picture, 0); gl.framebufferRenderbuffer(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.RENDERBUFFER, depth);
  gl.depthFunc(gl.LEQUAL); gl.blendFunc(gl.ONE, gl.ONE);
  const big = new OffscreenCanvas(1280, 720).getContext('2d', { willReadFrequently: true }); let over, overIs = -1;
  const draw = f => {
    const h = new DataView(f), n = i => h.getInt32(i * 4, true), F = new Float32Array(f, 20), time = h.getFloat32(4, true), solid = n(2), all = n(3), dots = n(4), light = F.subarray(16, 40), each = i => F.subarray(40 + i * 20, 60 + i * 20), rest = F.subarray(40 + all * 20);
    const place = (q, m, t) => { gl.uniformMatrix4fv(U(q, 'model'), false, m); gl.uniform3fv(U(q, 'tint'), t); }, mesh = m => gl.drawElements(gl.TRIANGLES, scene.count[m], gl.UNSIGNED_INT, scene.first[m] * 4);
    const use = q => { gl.useProgram(q); gl.uniformMatrix4fv(U(q, 'view'), false, F.subarray(0, 16)); gl.uniform1f(U(q, 'time'), time); N.forEach((k, i) => gl.uniform3fv(U(q, k), light.subarray(i * 3, i * 3 + 3))); place(q, I, [1, 1, 1]); };
    gl.bindFramebuffer(gl.FRAMEBUFFER, frame); gl.viewport(0, 0, W, H); gl.enable(gl.DEPTH_TEST); gl.depthMask(true); gl.disable(gl.BLEND); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    shape(points); use(object); for (let i = 0; i < solid; i++) { const d = each(i); place(object, d.subarray(1, 17), d.subarray(17, 20)); mesh(d[0]); } place(object, I, [1, 1, 1]); mesh(0);
    gl.bindBuffer(gl.ARRAY_BUFFER, moving); gl.bufferData(gl.ARRAY_BUFFER, rest, gl.DYNAMIC_DRAW); shape(moving); gl.drawArrays(gl.TRIANGLES, 0, dots); shape(points);
    if (water) { use(water); mesh(scene.water); } use(sky); gl.drawArrays(gl.TRIANGLES, 0, 3);
    gl.enable(gl.BLEND); gl.depthMask(false); use(glow); for (let i = solid; i < all; i++) { const d = each(i); place(glow, d.subarray(1, 17), d.subarray(17, 20)); mesh(d[0]); } gl.disable(gl.BLEND);
    gl.bindFramebuffer(gl.FRAMEBUFFER, null); gl.disable(gl.DEPTH_TEST); gl.useProgram(effect); gl.uniform2f(U(effect, 'px'), 1 / W, 1 / H); gl.uniform3fv(U(effect, 'grade'), scene.grade); gl.drawArrays(gl.TRIANGLES, 0, 3);
    const e = gl.getError(); if (e) bad.push('gl ' + e);
  };
  let next = bytes('/frame/' + list[0]);
  for (let k = 0; k < list.length; k++) {
    const f = await next; if (k + 1 < list.length) next = bytes('/frame/' + list[k + 1]);
    draw(f);
    const w = words[list[k]]; if (w !== overIs) { over = await createImageBitmap(await (await fetch('/words/' + w)).blob()); overIs = w; }
    big.imageSmoothingEnabled = true; big.imageSmoothingQuality = 'low'; big.drawImage(small, 0, 0, 1280, 720); big.drawImage(over, 0, 0);
    await fetch('/done/' + list[k], { method: 'POST', body: big.getImageData(0, 0, 1280, 720).data });
    if (bad.length) break;
  }
  const x = gl.getExtension('WEBGL_debug_renderer_info'); return { bad, by: x ? gl.getParameter(x.UNMASKED_RENDERER_WEBGL) : '' };
}, { scene, words, list });
await b.close(); server.close(); closeSync(file);
if (ff) { ff.stdin.end(); const [code] = await once(ff, 'close'); if (code) process.exit(code); }
if (told.bad.length) { console.error(told.bad); process.exit(1); }
console.log(`${dir.split('/').pop()}: ${list.length} pictures drawn, no shader or drawing errors (${told.by})`);
