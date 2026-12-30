// The real page in headless Chrome, as an iPhone of 390 x 844, against the real server on this Mac.
// It uses the projector's name (sent to 127.0.0.1), so the page runs as plain http, without a secure
// context, exactly as on the phone. Started by run.sh. Files are made here, nobody's.
import { spawn, execFileSync } from 'node:child_process';
import { chmodSync, mkdirSync, rmSync, writeFileSync, readFileSync, existsSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { createServer } from 'node:http';
import { createInterface } from 'node:readline';
import assert from 'node:assert/strict';

const out = process.argv[2], work = process.env.WORK, PORT = 18020, HOST = `projector-maple.example.ts.net:${PORT}`;
const CHROME = '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
const java = (cls, ...a) => [process.env.JAVA, ['-Djava.awt.headless=true', '-Dpage=assets/page', '-cp', process.env.CLASSES, 'ca.grandroid.sharing.' + cls, ...a]];
const wait = ms => new Promise(r => setTimeout(r, ms));
let n = 0;
const eq = (a, b, m) => { n++; assert.deepEqual(a, b, m); }, yes = (a, m) => { n++; assert.ok(a, m); };
const hash = f => createHash('sha256').update(readFileSync(f)).digest('hex');
const stop = [];
process.on('exit', () => { for (const f of stop) try { f(); } catch { /* gone */ } });
process.on('unhandledRejection', e => { console.error(e); process.exit(1); });

// ---------------------------------------------------------------- made-up files
mkdirSync(work + '/files', { recursive: true });
execFileSync(...java('MakeFiles', work + '/files'));
const ff = (...a) => execFileSync('ffmpeg', ['-v', 'error', '-y', ...a]);
const F = f => work + '/files/' + f;
ff('-f', 'lavfi', '-i', 'testsrc2=s=1280x720:r=30:d=6', '-f', 'lavfi', '-i', 'sine=440:d=6', '-vf', 'noise=alls=40:allf=t', '-c:v', 'libx264', '-preset', 'ultrafast', '-b:v', '20M', '-minrate', '20M', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-shortest', F('film.mp4'));
ff('-f', 'lavfi', '-i', 'sine=330:d=42', '-c:a', 'aac', F('Evening on the lake.m4a'));

// ---------------------------------------------------------------- the server
const server = spawn(...java('MacServer', work + '/data', String(PORT), HOST.split(':')[0]));
stop.push(() => server.kill('SIGKILL'));
server.stderr.on('data', () => { });
const lines = createInterface({ input: server.stdout })[Symbol.asyncIterator]();
assert.match((await lines.next()).value, /^ready/);
const tell = async c => { server.stdin.write(c + '\n'); return (await lines.next()).value; };
const list = async () => JSON.parse(await tell('list'));

// ---------------------------------------------------------------- Chrome
rmSync(work + '/chrome', { recursive: true, force: true });
const chrome = spawn(CHROME, ['--headless=new', '--remote-debugging-port=0', `--user-data-dir=${work}/chrome`, '--no-first-run', '--disable-gpu', '--hide-scrollbars', '--mute-audio', '--disable-background-networking', '--disable-component-update', '--disable-sync',
  '--disk-cache-size=1000000', '--host-resolver-rules=MAP *.example.ts.net 127.0.0.1, MAP other.example.org 127.0.0.1, MAP * ~NOTFOUND, EXCLUDE 127.0.0.1', 'about:blank']);
stop.push(() => chrome.kill('SIGKILL'));
const ws = await new Promise((ok, no) => { let s = ''; chrome.stderr.on('data', d => { s += d; const m = s.match(/ws:\/\/\S+/); if (m) ok(m[0]); }); setTimeout(() => no(new Error('no Chrome')), 20000); });
const socket = new WebSocket(ws);
await new Promise(r => { socket.onopen = r; });
let ids = 0;
const calls = new Map(), hears = new Map();
socket.onmessage = e => { const m = JSON.parse(e.data); if (m.id) { const c = calls.get(m.id); calls.delete(m.id); if (m.error) c.no(new Error(JSON.stringify(m.error))); else c.ok(m.result); } else if (hears.has(m.sessionId)) hears.get(m.sessionId)(m); };
const send = (method, params = {}, sessionId) => new Promise((ok, no) => { const id = ++ids; calls.set(id, { ok, no }); socket.send(JSON.stringify({ id, method, params, sessionId })); });

const IPHONE = 'Mozilla/5.0 (iPhone; CPU iPhone OS 18_7 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Mobile/15E148 Safari/604.1';
async function open(url, { w = 390, h = 844, ua = IPHONE } = {}) {
  const { browserContextId } = await send('Target.createBrowserContext'), { targetId } = await send('Target.createTarget', { url: 'about:blank', browserContextId });
  const { sessionId } = await send('Target.attachToTarget', { targetId, flatten: true }), c = (m, p) => send(m, p, sessionId), bad = [];
  hears.set(sessionId, m => {
    if (m.method === 'Runtime.exceptionThrown') bad.push(m.params.exceptionDetails.exception?.description || m.params.exceptionDetails.text);
    if (m.method === 'Log.entryAdded' && !/Failed to load resource/.test(m.params.entry.text)) bad.push(m.params.entry.text);
  });
  for (const d of ['Page', 'Runtime', 'DOM', 'Log', 'Network']) await c(d + '.enable');
  const size = (w, h) => c('Emulation.setDeviceMetricsOverride', { width: w, height: h, deviceScaleFactor: 2, mobile: true });
  await size(w, h);
  await c('Emulation.setUserAgentOverride', { userAgent: ua });
  await c('Page.navigate', { url });
  const p = {
    c, bad, size,
    async js(s) { const r = await c('Runtime.evaluate', { expression: s, awaitPromise: true, returnByValue: true }); if (r.exceptionDetails) throw new Error(r.exceptionDetails.exception?.description || r.exceptionDetails.text); return r.result.value; },
    async until(s, what, ms = 15000) { for (const end = Date.now() + ms; Date.now() < end; await wait(60)) if (await p.js(s).catch(() => false)) { n++; return; } throw new Error(`waited for ${what || s}. The page says: ${await p.text()}`); },
    text: () => p.js(`document.querySelector('#app').innerText`),
    says: t => p.until(`document.querySelector('#app').innerText.includes(${JSON.stringify(t)})`, `"${t}"`),
    /** A finger on the middle of it: it must be on the screen and nothing may lie over it. */
    async tap(sel) {
      const at = await p.js(`(()=>{const f=t=>[...document.querySelectorAll('button')].filter(b=>b.offsetWidth&&b.innerText.trim()===t).pop();const e=${sel.startsWith('=') ? `f(${JSON.stringify(sel.slice(1))})` : `document.querySelector(${JSON.stringify(sel)})`};if(!e)return null;e.scrollIntoView({block:'nearest'});const r=e.getBoundingClientRect(),x=r.x+r.width/2,y=r.y+r.height/2,o=document.elementFromPoint(x,y);return {x,y,ok:e===o||e.contains(o),off:e.disabled,h:r.height,w:r.width}})()`);
      assert.ok(at, 'no ' + sel); assert.ok(at.ok, sel + ' is covered'); assert.ok(!at.off, sel + ' is off'); yes(at.h >= 44 && at.w >= 44, `${sel} is small: ${at.w} x ${at.h}`);
      for (const type of ['mousePressed', 'mouseReleased']) await c('Input.dispatchMouseEvent', { type, x: at.x, y: at.y, button: 'left', clickCount: 1 });
    },
    async type(sel, t) { await p.js(`(()=>{const e=document.querySelector(${JSON.stringify(sel)});e.focus();e.select()})()`); await c('Input.insertText', { text: t }); },
    async files(sel, ...f) { const { root } = await c('DOM.getDocument'), { nodeId } = await c('DOM.querySelector', { nodeId: root.nodeId, selector: sel }); await c('DOM.setFileInputFiles', { nodeId, files: f.map(F) }); },
    async shot(name) { await wait(150); const r = await c('Page.captureScreenshot', { format: 'png' }); writeFileSync(`${out}/${name}.png`, Buffer.from(r.data, 'base64')); await p.fits(name); },
    /** Nothing sticks out at the side, and no text is smaller than 14. */
    async fits(name) {
      const x = await p.js(`(()=>{const o=[];for(const e of document.querySelectorAll('#app *')){if(e.closest('.tv')||e.closest('svg')||!e.offsetWidth)continue;const r=e.getBoundingClientRect();if(r.right>innerWidth+1||r.left<-1)o.push(e.className||e.tagName);const s=getComputedStyle(e);if(e.innerText&&!e.children.length&&parseFloat(s.fontSize)<14)o.push('small '+e.innerText);if(parseFloat(s.borderRadius))o.push('round '+e.className)}if(/family/i.test(document.querySelector('#app').innerText))o.push('says family');return o})()`);
      eq(x, [], name);
    }
  };
  return p;
}
const ago = Date.now();
const step = t => console.log(`  ${t}`);

// ---------------------------------------------------------------- the first time
const p = await open(`http://${HOST}/`);
await p.says('First put this page on your Home Screen');
eq(await p.js('isSecureContext'), false); eq(await p.js('document.title'), 'Maple');
await p.shot('phone-01-first');
await p.tap('#stay');
await p.says('The 6 numbers on the projector');
const code = await tell('code');
yes(await p.js(`document.querySelector('#start').disabled`));
await p.type('#six', String((+code + 1) % 1e6).padStart(6, '0')); await p.type('#name', 'Sam');
await p.tap('#start');
await p.says('Those are not the numbers. 4 tries left.');
await p.shot('phone-02-numbers');
await p.type('#six', code); await p.tap('#start');
await p.says('New message');
yes(await p.js(`document.querySelector('#send').disabled`));
await p.shot('phone-03-new');
step('connected');

// ---------------------------------------------------------------- photos and a note
await p.type('#note', 'The garden this morning. The red one came back! 🌼');
await p.says('151 letters left');
await p.files('#pics', 'wide.jpg', 'turned.jpg', 'drawn.png');
await p.until(`document.querySelectorAll('.att img').length===3`, 'three photos');
await p.until(`!document.querySelector('#send').disabled`);
const chosen = () => p.js(`[...document.querySelectorAll('.tv .btn.on')].map(b=>b.innerText.replace(/[^A-Za-z]+/g,' ').trim()).join()`); eq(await chosen(), 'Thumbs up OK');
await p.shot('phone-04-ready');
await p.tap('#send');
await p.says('Not seen yet');
let l = await list();
eq(l.length, 1); eq(l[0].note, 'The garden this morning. The red one came back! 🌼'); eq(l[0].from, 'Sam'); eq(l[0].photos.length, 3);
const shape = f => execFileSync('ffprobe', ['-v', 'error', '-show_entries', 'stream=width,height', '-of', 'csv=p=0', f]).toString().trim();
eq(l[0].photos.map(shape), ['1920,1080', '1440,1920', '1000,1000']);
const colour = (f, x, y) => [...execFileSync('ffmpeg', ['-v', 'error', '-i', f, '-vf', `crop=2:2:${x}:${y}`, '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-'])].slice(0, 3).map(v => v > 128 ? 1 : 0).join('');
eq([[300, 400], [1100, 400], [300, 1500], [1100, 1500]].map(a => colour(l[0].photos[1], ...a)), ['100', '010', '001', '111'], 'upright: red, green, blue, white');
for (const f of l[0].photos) yes(!readFileSync(f).includes('Exif') && readFileSync(f).length < 3e6, 'nothing but the picture');
await p.until(`document.querySelector('.it img').naturalWidth>0`);
step('photos, upright, 1920 at most, nothing else in them');

// ---------------------------------------------------------------- the answers
await tell('see'); await p.js('look()'); await p.says('Seen today, ');
yes(!(await p.js(`!!document.querySelector('.st.up')`)));
await tell('thumb'); await p.js('look()'); await p.until(`!!document.querySelector('.st.up svg[aria-label="Thumbs up"]')`);
step('seen, and a thumbs up');

// ---------------------------------------------------------------- a song
await p.tap('=New'); eq(await p.js(`document.querySelector('#note').value`), '');
await p.tap('#add-song'); await p.says('are locked'); await p.shot('phone-05-song');
await p.files('#songs', 'words.txt'); await p.says('Maple cannot play this');
await p.files('#songs', 'Evening on the lake.m4a'); await p.says('Evening on the lake');
await p.files('#pics', 'small.jpg'); await p.until(`document.querySelectorAll('.att img').length===1`);
await p.type('#note', 'Here is the song I was telling you about.');
eq(await chosen(), 'Play OK');
await p.shot('phone-06-song-ready');
await p.tap('#send'); await p.until(`document.querySelectorAll('.it').length===2`);
l = await list(); eq(l[0].play.kind, 'song'); eq(l[0].play.seconds, 42); eq(l[0].play.name, 'Evening on the lake'); eq(hash(l[0].play.file), hash(F('Evening on the lake.m4a')));
step('a song with a photo');

// ---------------------------------------------------------------- a video, and the projector goes off on the way
await p.tap('=New');
await p.files('#pics', 'small.jpg', 'film.mp4'); await p.says('Video, 6 seconds'); await p.says('A video goes alone.');
await p.until(`!document.querySelector('#send').disabled`);
eq(await chosen(), 'Play OK');
await p.shot('phone-07-video-ready');
await p.type('#note', 'He would not give the ball back!');
await p.c('Network.emulateNetworkConditions', { offline: false, latency: 20, downloadThroughput: 5e6, uploadThroughput: 4e6 });
await p.tap('#send'); await p.says('Keep this page open.');
await p.until(`parseFloat(document.querySelector('.bar i').style.width)>30`);
await p.shot('phone-08-sending');
await tell('off'); await p.says('Maple does not answer');
const part = readdirSync(work + '/data/sdcard/Movies/Family'); eq(part.length, 1); yes(part[0].endsWith('.part'));
await p.shot('phone-09-went-off');
await p.tap('=New'); await p.says('Maple does not answer'); await p.shot('phone-10-off'); await p.tap('=Sent');
await wait(1000); await tell('on');
await p.c('Network.emulateNetworkConditions', { offline: false, latency: 0, downloadThroughput: -1, uploadThroughput: -1 });
await p.until(`document.querySelectorAll('.it').length===3`, 'the video', 25000);
l = await list(); eq(l[0].play.kind, 'video'); eq(hash(l[0].play.file), hash(F('film.mp4'))); eq(l[0].play.seconds, 6); eq(shape(l[0].play.still), '1280,720');
yes(!(await p.text()).includes('does not answer'));
step('a video of ' + Math.round(readFileSync(F('film.mp4')).length / 1e6) + ' MB, cut off, whole in the end');

// ---------------------------------------------------------------- YouTube
await p.tap('=New'); await p.tap('#add-link'); await p.type('#yt', 'https://example.org/x'); await p.tap('#add'); await p.says('That is not a link to a YouTube video.'); await p.shot('phone-11-link'); await p.tap('=Cancel');
await p.type('#note', 'A tune for a rainy day. https://youtu.be/dQw4w9WgXcQ?si=abc');
await p.says('YouTube video'); eq(await p.js(`document.querySelector('#note').value`), 'A tune for a rainy day.');
await p.tap('#send'); await p.until(`document.querySelectorAll('.it').length===4`);
eq((await list())[0].play.video, 'dQw4w9WgXcQ');
step('a YouTube link from the note');

// ---------------------------------------------------------------- too much
await p.tap('=New');
await p.files('#pics', ...Array.from({ length: 12 }, (_, i) => `many${i}.jpg`), 'broken.jpg', 'words.txt'); await p.says('10 photos at most.');
await p.until(`!document.querySelector('#send').disabled`); eq(await p.js(`document.querySelectorAll('.att img').length`), 10); await p.shot('phone-12-ten');
for (let i = 0; i < 10; i++) await p.tap('.att button');
await p.files('#pics', 'broken.jpg'); await p.says('One photo could not be opened.');
await p.files('#pics', 'words.txt'); await p.says('Maple cannot show one of these.');
await p.type('#note', 'x'.repeat(230)); await p.says('0 letters left'); eq(await p.js(`document.querySelector('#note').value.length`), 200);
await p.type('#note', '<b>bold</b> <img src=x onerror=alert(1)>'); await p.tap('#send'); await p.says('<b>bold</b>'); eq(await p.js(`document.querySelectorAll('.it b,.it p img').length`), 0);
await tell('room 5000000'); await p.js('look()'); await p.until(`S.state.room===5000000`);
await p.tap('=New'); await p.files('#pics', 'film.mp4'); await p.says('There is no room for this'); yes(await p.js(`document.querySelector('#send').disabled`)); await p.shot('phone-13-no-room');
await p.tap('.att button'); yes(!(await p.text()).includes('no room'));
await tell('room 50000000'); await p.js('look()'); await p.until(`S.state.room===50000000`);
await p.files('#pics', 'film.mp4'); await p.until(`!document.querySelector('#send').disabled`);
await tell('room 5000000'); await p.tap('#send'); await p.says('There is no room for this'); yes(await p.js(`!!S.draft.play`), 'nothing is lost');      // it filled up meanwhile
await p.tap('.att button'); await tell('room 1700000000'); await p.js('look()'); await p.until(`S.state.room===1700000000`);
eq((await list()).length, 5);
step('ten photos, broken files, 200 letters, no room');

// ---------------------------------------------------------------- stop sending
await p.files('#pics', 'film.mp4'); await p.until(`!document.querySelector('#send').disabled`);
await p.c('Network.emulateNetworkConditions', { offline: false, latency: 20, downloadThroughput: 5e6, uploadThroughput: 2e6 });
await p.tap('#send'); await p.until(`parseFloat(document.querySelector('.bar i').style.width)>10`); await p.tap('#stop'); await p.says('New message'); yes(await p.js(`!!S.draft.play&&!S.send`));
await p.c('Network.emulateNetworkConditions', { offline: false, latency: 0, downloadThroughput: -1, uploadThroughput: -1 });
await p.tap('.att button'); for (let i = 0; i < 50 && readdirSync(work + '/data/sdcard/Movies/Family').length > 1; i++) await wait(100);
eq(readdirSync(work + '/data/sdcard/Movies/Family').length, 1);
step('stopped, and nothing is left of it');

// ---------------------------------------------------------------- phones
await p.tap('=Phones'); await p.says('1.7 GB free.');
await p.type('#name', 'Sam B'); await p.js(`document.activeElement.blur()`); await p.until(`S.name==='Sam B'`);
await p.tap('#another'); await p.says('Works for 5 minutes'); await p.shot('phone-14-another');
const six = (await p.js(`document.querySelector('.code').innerText`)).replace(' ', ''); eq(six, await tell('code'));
const q = await open(`http://${HOST}/`, { w: 820, h: 1180, ua: IPHONE.replace(/iPhone(?!;)/, 'iPad').replace('(iPhone;', '(iPad;') });
await q.says('First put this page'); await q.tap('#stay'); await q.shot('pad-01-numbers'); await q.type('#six', six); await q.type('#name', 'Alex'); await q.tap('#start'); await q.says('New message');
await q.type('#note', 'Good morning! It is snowing here, and very quiet. I hope you have a lovely, slow day.'); await q.shot('pad-02-new'); await q.tap('#send'); await q.says('Alex, Today'); await q.shot('pad-03-sent');
await p.tap('=Done'); await p.js('look()'); await p.says('Alex, iPad'); await p.shot('phone-15-phones');
await p.tap('=Sent'); await p.says('Good morning!'); await p.shot('phone-16-sent');
await p.tap('=Phones'); await p.js(`[...document.querySelectorAll('.set button')][1].id='other'`); await p.tap('#other'); await p.says('Remove Alex, iPad?'); await p.tap('#yes');
await p.until(`document.querySelectorAll('.set').length===1`);
await q.js('look()'); await q.says('The 6 numbers on the projector'); eq(q.bad, []);
step('a second phone comes, sends and goes');

// ---------------------------------------------------------------- remove a message
await p.tap('=Sent'); await p.until(`document.querySelectorAll('.it').length===6`);
const gone = (await list()).at(-1); yes(existsSync(gone.photos[0]));
await p.js(`[...document.querySelectorAll('.it>button')].at(-1).id='last'`); await p.tap('#last'); await p.says('its photos leave the picture frame'); await p.shot('phone-17-remove');
await p.tap('=Keep it'); eq((await list()).length, 6);
await p.tap('#last'); await p.tap('#yes'); await p.until(`document.querySelectorAll('.it').length===5`); yes(!existsSync(gone.photos[0]));
step('removed, with its photos');

// ---------------------------------------------------------------- opened again; turned; another web page
await p.c('Page.reload'); await p.says('New message'); await p.tap('=Sent'); await p.until(`document.querySelectorAll('.it').length===5`);
await p.size(844, 390); await p.shot('phone-18-lying'); await p.tap('=New'); await p.fits('lying'); await p.size(390, 844);
await p.size(320, 568); await p.fits('small phone'); await p.shot('phone-19-small'); await p.size(390, 844);
// The projector cannot save: it says so, and goes on by itself when it can.
chmodSync(work + '/data/own/sending', 0o555); await p.type('#note', 'Try again'); await p.tap('#send'); await p.says('Maple could not save this'); await p.shot('phone-20-not-saved');
chmodSync(work + '/data/own/sending', 0o755); await p.until(`!S.send&&S.msgs[0].note==='Try again'`);
const evil = createServer((r, s) => { s.setHeader('Content-Type', 'text/html'); s.end('<title>x</title><div id=app></div>'); }); await new Promise(r => evil.listen(18021, '127.0.0.1', r)); stop.push(() => evil.close());
const key = await p.js(`localStorage.getItem('key')`), before = (await list()).length;
const e = await open('http://other.example.org:18021/'); await e.until(`document.title==='x'`);
for (const [m, path, mode] of [['GET', '/api/hello', 'cors'], ['GET', '/api/messages', 'cors'], ['POST', '/api/code', 'no-cors'], ['POST', '/api/pair', 'no-cors'], ['DELETE', '/api/messages/' + gone.id, 'cors']])
  eq(await e.js(`fetch('http://${HOST}${path}',{method:'${m}',mode:'${mode}',${mode === 'cors' ? `headers:{'X-Sharing-Key':'${key}'}` : `body:'{}'`}}).then(r=>r.type+r.status,()=>'no')`).then(x => x === 'no' || x === 'opaque0'), true, path);
eq((await list()).length, before);
// A name that points at the projector's address (DNS rebinding): same address, another name.
const r = await open(`http://other.example.org:${PORT}/`); await r.until(`document.body&&document.body.innerText.includes('host')`); eq(await r.js(`document.body.innerText`), '{"error":"host"}');
eq(p.bad, []);
step('opened again, turned, and another web page gets nothing');
// ---------------------------------------------------------------- what goes wrong for a sender: each with a phone of its own
const slowly = (x, up) => x.c('Network.emulateNetworkConditions', { offline: false, latency: up ? 20 : 0, downloadThroughput: up ? 5e6 : -1, uploadThroughput: up || -1 });
const bar = `parseFloat(document.querySelector('.bar i').style.width)`;
async function phone(name) {
  const x = await open(`http://${HOST}/`);
  await x.says('First put this page'); await x.tap('#stay'); await x.type('#six', await tell('fresh')); await x.type('#name', name); await x.tap('#start'); await x.says('New message');
  await x.until('!!S.state');
  return x;
}
const trouble = {
  async 'room was made: Send works again'(x) {
    await tell('room 5000000'); await x.js('look()'); await x.until(`S.state.room===5000000`);
    await x.files('#pics', 'film.mp4'); await x.says('There is no room for this');
    await tell('room 1700000000'); await x.tap('=Show sent messages'); await x.until(`S.state.room===1700000000`); await x.tap('=New');
    await x.until(`!document.querySelector('#send').disabled&&!document.querySelector('#app').innerText.includes('no room')`, 'Send to work again', 4000);
  },
  async 'the page was closed while it sent: it says so, keeps the words, and gives the room back'(x) {
    const n = (await list()).length, room = () => x.js(`ask('GET','/api/state').then(s=>s.room)`), was = await room();
    await x.type('#note', 'Look at him go'); await x.files('#pics', 'film.mp4'); await x.until(`!document.querySelector('#send').disabled`);
    await slowly(x, 4e6); await x.tap('#send'); await x.until(bar + '>20'); await x.c('Page.reload'); await slowly(x);
    await x.says('Your last message was not sent'); eq(await x.js(`document.querySelector('#note').value`), 'Look at him go');
    await x.shot('phone-21-was-closed');
    eq(await room(), was); eq((await list()).length, n); eq(readdirSync(work + '/data/sdcard/Movies/Family').filter(f => f.endsWith('.part')), []);
    await x.c('Page.reload'); await x.until('!!S.state'); await wait(300); yes(!(await x.text()).includes('was not sent'), 'said once');
  },
  async 'the page was closed just before the end: the message goes out'(x) {
    const n = (await list()).length, id = await x.js('uuid()');
    await x.js(`ask('POST','/api/messages',{id:'${id}',sentAt:Date.now(),note:'Nearly',photos:[],play:null}).then(()=>localStorage.setItem('sending',JSON.stringify({id:'${id}',note:'Nearly'})))`);
    await x.c('Page.reload'); await x.until('!!S.state'); await wait(500);
    const l = await list(); eq(l.length, n + 1); eq(l[0].id, id); yes(!(await x.text()).includes('was not sent')); eq(await x.js(`localStorage.getItem('sending')`), null);
  },
  async 'YouTube links as people paste them'(x) {
    const ID = 'dQw4w9WgXcQ', all = [`https://www.youtube.com/watch?v=${ID}`, `https://youtu.be/${ID}?si=x`, `https://m.youtube.com/shorts/${ID}?feature=share`, `https://music.youtube.com/watch?v=${ID}&si=x`, `https://www.youtube.com/live/${ID}`,
      `https://www.youtube.com/watch?app=desktop&v=${ID}&list=RD1`, `youtu.be/${ID}`, `www.youtube.com/watch?v=${ID}`, `Listen (https://youtu.be/${ID}).`, `Listen: https://youtu.be/${ID}, please`, `Watch "A tune" on YouTube\nhttps://youtu.be/${ID}?si=x`];
    const bad = [];
    for (const t of all) {
      await x.js(`(()=>{S.draft=empty();N.note.value=${JSON.stringify(t)};typed()})()`);
      if (await x.js(`S.draft.play&&S.draft.play.url`) !== `https://www.youtube.com/watch?v=${ID}`) bad.push('note: ' + t);
      await x.js(`(()=>{S.draft=empty();sheet('link');document.querySelector('#yt').value=${JSON.stringify(t.replace('\n', ' '))};document.querySelector('#add').click()})()`);
      if (await x.js(`S.draft.play&&S.draft.play.url`) !== `https://www.youtube.com/watch?v=${ID}`) bad.push('sheet: ' + t);
      await x.js('sheet(null)');
    }
    for (const t of ['https://example.org/youtube.com', `https://notyoutube.com/watch?v=${ID}`, `https://youtube.com.example.org/watch?v=${ID}`, 'https://www.youtube.com/playlist?list=PL1', 'https://vimeo.com/1']) {
      await x.js(`(()=>{S.draft=empty();N.note.value=${JSON.stringify(t)};typed()})()`);
      if (await x.js(`S.draft.play||S.draft.note!==${JSON.stringify(t)}`)) bad.push('not YouTube: ' + t);
    }
    await x.js(`(()=>{S.draft=empty();N.note.value='Look https://youtu.be/${ID}, please';typed()})()`); eq(bad, []); eq(await x.js(`S.draft.note`), 'Look, please');
  },
  async 'nothing more can be added while photos are made ready'(x) {
    await x.js(`(()=>{window.seen=[];const d=drawNew;drawNew=()=>{d();if(S.busy)seen.push([N.addPics,N.addSong,N.addLink].map(b=>b.disabled).join())}})()`);
    await x.files('#pics', 'wide.jpg', 'turned.jpg', 'drawn.png'); await x.until(`document.querySelectorAll('.att img').length===3&&!S.busy`);
    eq(await x.js(`[...new Set(seen)]`), ['true,true,true']); eq(await x.js(`N.addPics.disabled||N.addSong.disabled`), false);
  },
  async 'several broken photos are counted'(x) {
    await x.files('#pics', 'broken.jpg', 'broken.jpg', 'broken.jpg', 'small.jpg'); await x.until(`document.querySelectorAll('.att img').length===1&&!S.busy`);
    yes((await x.text()).includes('3 photos could not be opened.'), await x.text());
  },
  async 'no room for the last message while the next one is written: both are told apart'(x) {
    await x.files('#pics', 'film.mp4'); await x.until(`!document.querySelector('#send').disabled`); await slowly(x, 4e6);
    await x.tap('#send'); await x.until(bar + '>5'); await x.tap('=New'); await x.type('#note', 'The next one');
    await tell('room -600000000'); await x.says('The last message was not sent'); await slowly(x); await tell('room 1700000000');
    eq(await x.js(`document.querySelector('#note').value`), 'The next one'); await x.shot('phone-22-last-not-sent');
    await x.until(`!document.querySelector('#send').disabled`, 'Send for the next one', 4000);
  },
  async 'more than thirty messages, and one more: none is missing'(x) {
    await x.js(`(async()=>{for(let i=0;i<34;i++){const id=uuid();await ask('POST','/api/messages',{id,sentAt:Date.now(),note:'n'+i,photos:[],play:null});await ask('POST','/api/messages/'+id+'/done')}})()`);
    await x.tap('=Sent'); await x.until(`document.querySelectorAll('.it').length===30`); await x.js(`document.querySelector('#older').scrollIntoView()`); await x.tap('#older');
    const n = (await list()).length; await x.until(`document.querySelectorAll('.it').length===${n}`);
    await x.tap('=New'); await x.type('#note', 'One more'); await x.tap('#send'); await x.says('One more'); await x.js('look()'); await wait(600);
    eq(await x.js(`document.querySelectorAll('.it').length`), n + 1);
    eq(await x.js(`new Set([...document.querySelectorAll('.it p')].map(e=>e.innerText).filter(t=>/^n\\d+$/.test(t))).size`), 34);
  },
  async 'it does not claim to know why there is no answer'(x) {
    await tell('off'); try { await x.js('look()'); await x.says('Maple does not answer'); yes((await x.text()).includes('Tailscale'), await x.text()); } finally { await tell('on'); }
    await x.js('look()'); yes(!(await x.text()).includes('does not answer'));
  }
};
const failed = [];
for (const [what, f] of Object.entries(trouble)) {
  let x;
  try { x = await phone('Kim'); await f(x); eq(x.bad, []); step(what); } catch (e) { failed.push(what); console.log(`  FAILED ${what}: ${String(e.message).slice(0, 300)}`); }
  await tell('room 1700000000'); if (x) await x.c('Page.navigate', { url: 'about:blank' });
}
eq(failed, []);
eq(p.bad, []);
console.log(`phone: ${n} checks, ${Math.round((Date.now() - ago) / 1000)} s`);
process.exit(0);
