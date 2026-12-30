'use strict';
// The sender's page. Plain http on a private name: nothing here may need a secure context
// (no service worker, no clipboard, no crypto.randomUUID). What the server gives is only ever put in as text.

const NAME = document.body.dataset.name, PIECE = 4 * 1024 * 1024, MOST = 1920, LETTERS = 200, PHOTOS = 10;
const app = document.getElementById('app');

// ---------------------------------------------------------------- small helpers

function h(tag, props, ...kids) {
  const e = document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) {
    if (v == null || v === false) continue;
    if (k === 'on') for (const [n, f] of Object.entries(v)) e.addEventListener(n, f);
    else if (k === 'css') Object.assign(e.style, v);
    else if (k === 'value') e.value = v;
    else e.setAttribute(k === 'cls' ? 'class' : k, v === true ? '' : v);
  }
  e.append(...kids.flat().filter(k => k != null && k !== false));
  return e;
}
const tap = f => ({ click: f });
const SIGNS = {
  thumb: 'M1 21h4V9H1v12zm22-11c0-1.1-.9-2-2-2h-6.31l.95-4.57.03-.32c0-.41-.17-.79-.44-1.06L14.17 1 7.59 7.59C7.22 7.95 7 8.45 7 9v10c0 1.1.9 2 2 2h9c.83 0 1.54-.5 1.84-1.22l3.02-7.05c.09-.23.14-.47.14-.73v-2z',
  play: 'M6 3v18l15-9z', note: 'M9 3v11.2A3.8 3.8 0 1 0 11.5 18V8H20V3z',
  photo: 'M2 4h20v16H2zM4.500 17h15l-4.800-6.500-3.700 4.700-2.300-2.700z', letter: 'M2 5h20l-10 8zM2 7.500l10 8 10-8V19H2z',
  dots: 'M3 10h4v4H3zM10 10h4v4h-4zM17 10h4v4h-4z'
};
function sign(name, size, says) {
  const s = document.createElementNS('http://www.w3.org/2000/svg', 'svg'), p = document.createElementNS(s.namespaceURI, 'path');
  for (const [k, v] of [['width', size], ['height', size], ['viewBox', '0 0 24 24'], ['fill', 'currentColor']]) s.setAttribute(k, v);
  if (says) { s.setAttribute('role', 'img'); s.setAttribute('aria-label', says); } else s.setAttribute('aria-hidden', 'true');
  p.setAttribute('d', SIGNS[name]);
  if (name === 'photo') p.setAttribute('fill-rule', 'evenodd');
  s.append(p);
  return s;
}
const letters = s => [...s].length;
const wait = ms => new Promise(r => setTimeout(r, ms));
const size = n => n >= 1e9 ? (n / 1e9).toFixed(1) + ' GB' : Math.max(1, Math.round(n / 1e6)) + ' MB';
const long = s => s < 60 ? Math.max(1, Math.round(s)) + (Math.round(s) === 1 ? ' second' : ' seconds') : Math.round(s / 60) + (Math.round(s / 60) === 1 ? ' minute' : ' minutes');

const DAYS = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];
const time = t => { const d = new Date(t); return (d.getHours() % 12 || 12) + ':' + String(d.getMinutes()).padStart(2, '0') + (d.getHours() < 12 ? ' AM' : ' PM'); };
function day(t) {
  const a = new Date(t), b = new Date(), y = a.getFullYear();
  a.setHours(0, 0, 0, 0); b.setHours(0, 0, 0, 0);
  const n = Math.round((b - a) / 864e5);
  return n <= 0 ? 'Today' : n === 1 ? 'Yesterday' : n < 7 ? DAYS[a.getDay()] : a.getDate() + ' ' + MONTHS[a.getMonth()] + (n < 300 ? '' : ' ' + y);
}
const when = t => { const d = day(t); return d === 'Today' || d === 'Yesterday' ? d + ', ' + time(t) : d; };
const seenWhen = t => { const d = day(t); return (d === 'Today' || d === 'Yesterday' ? d.toLowerCase() : d) + ', ' + time(t); };

/** A number for a message that no other has. */
function uuid() {
  const b = crypto.getRandomValues(new Uint8Array(16));
  b[6] = b[6] & 15 | 64; b[8] = b[8] & 63 | 128;
  const s = [...b].map(x => x.toString(16).padStart(2, '0')).join('');
  return s.slice(0, 8) + '-' + s.slice(8, 12) + '-' + s.slice(12, 16) + '-' + s.slice(16, 20) + '-' + s.slice(20);
}

const kept = {};    // when the phone lets us keep nothing
const keep = {
  get(k) { try { return localStorage.getItem(k); } catch (e) { return kept[k] || null; } },
  set(k, v) { kept[k] = v; try { if (v == null) localStorage.removeItem(k); else localStorage.setItem(k, v); } catch (e) { /* only until it closes */ } }
};
const DEVICE = /iPhone/.test(navigator.userAgent) ? 'iPhone' : /iPad/.test(navigator.userAgent) || /Mac/.test(navigator.userAgent) && navigator.maxTouchPoints > 1 ? 'iPad'
  : /Android/.test(navigator.userAgent) ? 'Android' : 'Computer';

/** We cannot tell which of these it is. */
const OFF = `It may be switched off or have no Wi-Fi, or Tailscale is off on this ${DEVICE === 'Computer' ? 'computer' : /iP/.test(DEVICE) ? DEVICE : 'phone'}.`;

// ---------------------------------------------------------------- what this page knows

const S = {
  key: keep.get('key'), name: keep.get('name') || '', tab: 'new', first: true,
  off: false, state: null, msgs: null, more: false, extra: [],     // extra: older ones, asked for
  draft: empty(), busy: '', notice: null, send: null, sheet: null, pair: { wrong: '', busy: false }
};
function empty() { return { note: '', photos: [], play: null }; }
const something = d => !!(d.note.trim() || d.photos.length || d.play);
const total = d => d.photos.reduce((n, p) => n + p.blob.size, 0) + (d.play ? (d.play.file ? d.play.file.size : 0) + (d.play.still ? d.play.still.blob.size : 0) : 0);

// ---------------------------------------------------------------- talking to the projector

class No extends Error { constructor(status, body) { super(String(status)); this.status = status; this.body = body || {}; } }

async function ask(method, path, body) {
  const c = new AbortController(), t = setTimeout(() => c.abort(), 15000), head = {};
  if (S.key) head['X-Sharing-Key'] = S.key;
  if (body) head['Content-Type'] = 'application/json';
  try {
    const r = await fetch(path, { method, headers: head, body: body ? JSON.stringify(body) : undefined, signal: c.signal, cache: 'no-store' });
    if (r.status === 204) return null;
    if (r.ok) return /json/.test(r.headers.get('Content-Type')) ? await r.json() : await r.blob();
    let b = null;
    try { b = await r.json(); } catch (e) { /* no words */ }
    throw new No(r.status, b);
  } finally { clearTimeout(t); }
}

/** One piece of a file. It gives up when nothing moves for half a minute. */
function put(path, blob, tell) {
  return new Promise((yes, no) => {
    const x = new XMLHttpRequest();
    let t;
    const alive = () => { clearTimeout(t); t = setTimeout(() => x.abort(), 30000); };
    x.open('PUT', path);
    x.setRequestHeader('X-Sharing-Key', S.key);
    x.upload.onprogress = e => { alive(); tell(e.loaded); };
    x.onload = () => { clearTimeout(t); let b = {}; try { b = JSON.parse(x.responseText); } catch (e) { /* no words */ } if (x.status === 200) yes(b); else no(new No(x.status, b)); };
    x.onerror = x.onabort = () => { clearTimeout(t); no(new Error('gone')); };
    alive();
    x.send(blob);
    if (S.send) S.send.now = x;
  });
}

/** This phone was removed, or the projector was set up afresh. */
function unknown() {
  keep.set('key', null);
  Object.assign(S, { key: null, first: false, sheet: null, msgs: null, extra: [], state: null, pair: { wrong: '', busy: false } });
  if (S.send) { S.draft = S.send.draft; S.send = null; }
  cut = null; keep.set('sending', null);
  build();
}

let asking = false;
/** What is new there. Once more before we say that it is off. */
async function look() {
  if (!S.key || asking) return;
  asking = true;
  for (let i = 0; i < 2; i++) {
    try {
      if (cut) await wasCut();
      const state = await ask('GET', '/api/state');
      const list = S.tab === 'sent' || !S.msgs ? await ask('GET', '/api/messages') : null;
      S.off = false;
      S.state = state;
      const me = state.phones.find(p => p.id === state.me);
      if (me && me.name !== S.name && document.activeElement !== N.name) { S.name = me.name; keep.set('name', S.name); }
      if (S.notice && S.notice.full) fits();          // there may be room now
      if (list) {
        // A new one pushes the oldest of these thirty out: it stays, with the older ones that were asked for.
        const end = list.more ? list.messages[list.messages.length - 1].seq : 0;
        if (S.extra.length) S.extra = [...(S.msgs || []).filter(m => m.seq < end && !S.extra.some(x => x.id === m.id)), ...S.extra];
        S.msgs = list.messages; S.more = S.extra.length ? S.more : list.more;
      }
      break;
    } catch (e) {
      if (e instanceof No && e.status === 401) { asking = false; return unknown(); }
      if (i === 0) await wait(1500); else S.off = true;
    }
  }
  asking = false;
  draw();
  if (!S.off && S.send && S.send.wake) S.send.wake();
}
/** The page was closed while it sent. If all of it had arrived it goes out now; if not, we say so and take back what is there. */
let cut = null;
try { cut = JSON.parse(keep.get('sending')); } catch (e) { /* nothing */ }
async function wasCut() {
  const { id, note } = cut;
  let sent = true;
  try { await ask('POST', `/api/messages/${id}/done`); } catch (e) {
    if (!(e instanceof No) || e.status === 401 || e.status >= 500) throw e;       // later
    sent = false;
    await ask('DELETE', '/api/messages/' + id);
  }
  cut = null;
  if (!S.send) keep.set('sending', null);
  if (sent) return;
  const again = note && !something(S.draft);
  if (again) { S.draft.note = note; N.note.value = note; }
  S.notice = { b: 'Your last message was not sent', t: `The page was closed too early. ${again ? 'Your words are here again. ' : ''}Please choose the photos, video or song again.` };
}
let beat;
function later() { clearTimeout(beat); beat = setTimeout(async () => { if (!document.hidden) await look(); later(); }, S.off ? 5000 : 10000); }
document.addEventListener('visibilitychange', () => { if (!document.hidden) { look(); later(); } });

// ---------------------------------------------------------------- pictures that need the key

const pictures = new Map();     // message id: address, or null while it comes
let coming = 0;
const line = [];
function small(m, img) {
  const u = pictures.get(m.id);
  if (u) { img.src = u; return; }
  if (u === undefined) { pictures.set(m.id, null); line.push(m.id); fetchSmall(); }
}
async function fetchSmall() {
  if (coming >= 2 || !line.length) return;
  coming++;
  const id = line.shift();
  try {
    const b = await ask('GET', `/api/messages/${id}/pictures/0?small=1`);
    pictures.set(id, URL.createObjectURL(b));
    for (const i of document.querySelectorAll(`img[data-id="${id}"]`)) i.src = pictures.get(id);
  } catch (e) { if (!(e instanceof No)) pictures.delete(id); }     // tried again when it is drawn again
  coming--;
  fetchSmall();
}

// ---------------------------------------------------------------- choosing

const first = async f => new Uint8Array(await f.slice(0, 12).arrayBuffer());
/** The same rule as on the projector, so that a long video is not sent for nothing. */
async function kind(f) {
  const b = await first(f), t = (i, n) => String.fromCharCode(...b.slice(i, i + n)), brand = t(8, 4);
  if (b.length < 12) return '';
  if (t(4, 4) === 'ftyp') return /^(hei.|hev.|mif1|msf1|avi.)$/.test(brand) ? 'photo' : /^3g/.test(brand) ? '' : /^M4A/.test(brand) || /^audio/.test(f.type) ? 'song' : 'video';
  if (/^(moov|mdat|wide|free|skip)$/.test(t(4, 4))) return 'video';
  if (t(0, 3) === 'ID3' || t(0, 4) === 'RIFF' && brand === 'WAVE' || b[0] === 255 && (b[1] & 0xE0) === 0xE0) return 'song';
  return /^image/.test(f.type) ? 'photo' : '';
}

function jpeg(from, w, h) {
  const s = Math.min(1, MOST / Math.max(w, h)), c = document.createElement('canvas');
  c.width = Math.max(1, Math.round(w * s)); c.height = Math.max(1, Math.round(h * s));
  const g = c.getContext('2d');
  g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height);
  g.imageSmoothingQuality = 'high';
  g.drawImage(from, 0, 0, c.width, c.height);
  return new Promise((yes, no) => c.toBlob(b => {
    const out = { blob: b, w: c.width, h: c.height };
    c.width = c.height = 0;                                      // phones have little memory for these
    if (b && b.type === 'image/jpeg') { out.url = URL.createObjectURL(b); yes(out); } else no(new Error('no picture'));
  }, 'image/jpeg', 0.86));
}

/** Drawn again: upright, no larger than needed, and with nothing in it but the picture. */
async function photo(file) {
  const u = URL.createObjectURL(file), i = new Image();
  try {
    await new Promise((yes, no) => { i.onload = yes; i.onerror = no; i.src = u; });
    return await jpeg(i, i.naturalWidth, i.naturalHeight);
  } finally { URL.revokeObjectURL(u); }
}

const within = (ms, p) => Promise.race([p, wait(ms).then(() => { throw new Error('too long'); })]);
const count = (n, one, more) => n === 1 ? one : n + more;
const event = (e, name) => new Promise((yes, no) => { e.addEventListener(name, yes, { once: true }); e.addEventListener('error', no, { once: true }); });

/** How long it is and, for a video, a still picture of it. The projector's chip gets the colours of such pictures wrong. */
async function measure(file, video) {
  const u = URL.createObjectURL(file), v = document.createElement(video ? 'video' : 'audio'), out = { seconds: 0, still: null };
  try {
    v.muted = true; v.playsInline = true; v.preload = 'auto';
    const ready = event(v, 'loadedmetadata');
    v.src = u; v.load();
    await within(8000, ready);
    if (isFinite(v.duration)) out.seconds = Math.round(v.duration);
    if (video && v.videoWidth) {
      const there = event(v, 'seeked');
      v.currentTime = Math.min(1, (v.duration || 0) / 3);
      await within(8000, there);
      if (v.readyState < 2) { const d = event(v, 'loadeddata'); const p = v.play(); if (p) p.then(() => v.pause()).catch(() => {}); await within(5000, d); }
      out.still = await jpeg(v, v.videoWidth, v.videoHeight);
    }
  } catch (e) { /* then without */ } finally { v.removeAttribute('src'); v.load(); URL.revokeObjectURL(u); }
  return out;
}

async function choose(files) {
  const d = S.draft, said = new Set();
  let broken = 0, strange = 0;
  let n = 0;
  S.notice = null;
  for (const f of files) {
    S.busy = files.length > 1 ? `Getting them ready, ${++n} of ${files.length}` : 'Getting it ready';
    drawNew();
    const k = await kind(f).catch(() => '');
    if (S.draft !== d) return;
    if (k === 'video') {
      const m = await measure(f, true);
      if (d.photos.length || d.play) said.add('A video goes alone. The rest was taken out.');
      d.photos = [];
      d.play = { kind: 'video', file: f, seconds: m.seconds, still: m.still };
    } else if (k === 'photo') {
      if (d.play && d.play.kind === 'video') { said.add('A video goes alone. The rest was taken out.'); continue; }
      if (d.photos.length >= PHOTOS) { said.add('10 photos at most. The rest was left out.'); continue; }
      try { d.photos.push(await photo(f)); } catch (e) { broken++; }
    } else strange++;
  }
  if (broken) said.add(count(broken, 'One photo', ' photos') + ' could not be opened.');
  if (strange) said.add(`${NAME} cannot show ${count(strange, 'one', '')} of these.`);
  S.busy = '';
  if (said.size) S.notice = { b: '', t: [...said].join(' ') };
  fits();
  drawNew();
}

async function song(f) {
  const d = S.draft;
  S.busy = 'Getting it ready'; S.notice = null; drawNew();
  const k = await kind(f).catch(() => '');
  if (k !== 'song' && !(k === 'video' && /\.(m4a|mp4|qta)$/i.test(f.name))) {
    S.busy = ''; S.notice = { b: `${NAME} cannot play this`, t: 'A song must be MP3, M4A, AAC or WAV.' };
    return drawNew();
  }
  const m = await measure(f, false);
  S.busy = '';
  if (S.draft === d) d.play = { kind: 'song', file: f, seconds: m.seconds, name: [...f.name.replace(/\.[^.]*$/, '')].slice(0, 60).join('') };
  fits();
  drawNew();
}

/** The first link to YouTube in these words, also without https:// or with a comma after it. */
function linkIn(t) {
  const m = t.match(/https?:\/\/(?:www\.|m\.|music\.)?(?:youtu\.be|youtube\.com)\/\S+/i) || t.match(/(?:^|[\s(<"'])((?:www\.|m\.|music\.)?(?:youtu\.be|youtube\.com)\/\S+)/i);
  const text = m ? (m[1] || m[0]).replace(/[.,;:!?)\]>"'\u201d\u2019]+$/, '') : '';
  return { text, url: text && video(/^http/i.test(text) ? text : 'https://' + text) };
}
function video(link) {
  let u;
  try { u = new URL(link); } catch (e) { return ''; }
  const host = u.hostname.toLowerCase(), p = u.pathname.split('/');
  const id = host === 'youtu.be' ? p[1] : /^((www|m|music)\.)?youtube\.com$/.test(host) ? (/^(shorts|live|embed)$/.test(p[1]) ? p[2] : p[1] === 'watch' ? u.searchParams.get('v') : '') : '';
  return /^[A-Za-z0-9_-]{11}$/.test(id || '') ? 'https://www.youtube.com/watch?v=' + id : '';
}

/** Says it before anything is sent. */
function fits(need, room) {
  need = need || total(S.draft);
  if (room == null) room = S.state ? S.state.room : Infinity;
  if (S.notice && S.notice.full) S.notice = null;
  if (need <= room) return true;
  S.notice = { full: true, b: 'There is no room for this', t: `It needs ${size(need)}. ${NAME} has room for ${room ? size(room) : 'nothing more'}. Send ${S.draft.play && S.draft.play.kind === 'video' ? 'a shorter video' : 'less'}, or remove an old message with a video.` };
  return false;
}

// ---------------------------------------------------------------- sending

function start() {
  const d = S.draft;
  if (S.send || !something(d) || !fits()) return drawNew();
  const p = d.play, blobs = d.photos.map(x => x.blob);
  const meta = { id: uuid(), sentAt: Date.now(), note: d.note.trim(), photos: blobs.map(b => b.size), play: null };
  if (p && p.kind === 'video') { meta.play = { kind: 'video', size: p.file.size, seconds: p.seconds }; if (p.still) { meta.play.still = p.still.blob.size; blobs.push(p.still.blob); } blobs.push(p.file); }
  if (p && p.kind === 'song') { meta.play = { kind: 'song', size: p.file.size, seconds: p.seconds, name: p.name }; blobs.push(p.file); }
  if (p && p.kind === 'youtube') meta.play = { kind: 'youtube', url: p.url };
  keep.set('sending', JSON.stringify({ id: meta.id, note: d.note }));
  S.send = { meta, blobs, draft: d, all: blobs.reduce((n, b) => n + b.size, 0), have: 0, broke: '' };
  S.draft = empty();
  S.notice = null;
  N.note.value = '';
  tab('sent');
  run(S.send);
}

function progress(s, n) { s.have = n; if (N.fill) N.fill.style.width = (s.all ? Math.min(100, n / s.all * 100) : 50) + '%'; }

async function run(s) {
  const base = '/api/messages/' + s.meta.id;
  while (S.send === s) {
    try {
      const r = await ask('POST', '/api/messages', s.meta);
      if (S.send !== s) return;
      let before = 0;
      if (s.broke) { s.broke = ''; S.off = false; draw(); }
      for (const p of r.parts) {
        let at = p.have;
        while (at < p.size) {
          progress(s, before + at);
          const from = at;
          at = (await put(`${base}/parts/${p.n}?at=${at}`, s.blobs[p.n].slice(at, at + PIECE), n => progress(s, before + Math.min(p.size, from + n)))).have;
          if (S.send !== s) return;
        }
        before += p.size;
      }
      progress(s, s.all);
      const m = await ask('POST', base + '/done');
      if (S.send !== s) return;
      S.send = null;
      keep.set('sending', null);
      const f = s.draft.photos[0] || s.draft.play && s.draft.play.still;
      if (f) pictures.set(m.id, f.url);
      for (const x of s.draft.photos.slice(1)) URL.revokeObjectURL(x.url);
      S.msgs = [m, ...(S.msgs || []).filter(x => x.id !== m.id)];
      draw();
      look();
      return;
    } catch (e) {
      if (S.send !== s) return;
      if (e instanceof No) {
        if (e.status === 401) return unknown();
        if (e.status === 409 || e.status === 404) { await wait(500); continue; }      // asks again how much is there
        if (e.status < 500 || e.status === 507) {
          if (!back(s)) S.notice = { b: 'The last message was not sent', t: e.status === 507 ? `${NAME} has no room for it. This is the next one.` : `${NAME} did not take it. This is the next one.` };
          else if (e.status === 507) fits(e.body.need, e.body.room);
          else S.notice = { b: 'This was not sent', t: e.status === 415 ? `${NAME} cannot show this kind of file.` : `${NAME} did not take it. Try it another way.` };
          return tab('new');
        }
      }
      s.broke = e instanceof No ? 'storage' : 'off';
      S.off = !(e instanceof No);
      draw();
      await Promise.race([wait(5000), new Promise(r => { s.wake = r; })]);
      s.wake = null;
    }
  }
}

/** Not sent: everything is in the new message again. False if another one was begun there. */
function back(s) {
  S.send = null;
  keep.set('sending', null);
  if (s.now) s.now.abort();
  ask('DELETE', '/api/messages/' + s.meta.id).catch(() => {});
  if (something(S.draft)) return false;
  S.draft = s.draft; N.note.value = s.draft.note;
  return true;
}

// ---------------------------------------------------------------- the screens

const N = {};       // the parts of the page that stay, so that the keyboard does not close while someone writes

function build() {
  for (const k of Object.keys(N)) delete N[k];
  if (!S.key) {
    const home = navigator.standalone === true || matchMedia('(display-mode: standalone)').matches;
    return S.first && !home && /iP|Mac/.test(navigator.userAgent) && DEVICE !== 'Computer' ? buildFirst() : buildPair();
  }
  N.title = h('h1'); N.note = h('textarea', { id: 'note', placeholder: 'Write a few words', 'aria-label': 'Note' }); N.left = h('span');
  N.note.value = S.draft.note;
  N.note.addEventListener('input', typed);
  N.pics = h('input', { type: 'file', accept: 'image/*,video/*', multiple: true, hidden: true, id: 'pics', on: { change: e => { const f = [...e.target.files]; if (f.length) choose(f).finally(() => { N.pics.value = ''; }); } } });
  N.songs = h('input', { type: 'file', accept: 'audio/*,.mp3,.m4a,.aac,.wav', hidden: true, id: 'songs', on: { change: e => { const f = e.target.files[0]; S.sheet = null; draw(); if (f) song(f).finally(() => { N.songs.value = ''; }); } } });
  N.addPics = h('button', { type: 'button', id: 'add-pics', on: tap(() => N.pics.click()) }, sign('photo', 30), 'Photos or video');
  N.addSong = h('button', { type: 'button', id: 'add-song', on: tap(() => sheet('song')) }, sign('note', 28), 'Song');
  N.addLink = h('button', { type: 'button', id: 'add-link', on: tap(() => sheet('link')) }, sign('play', 28), 'YouTube');
  N.say = h('div'); N.att = h('div', { cls: 'att' }); N.wait = h('p', { cls: 'wait', role: 'status', hidden: true });
  N.tv = h('div', { cls: 'tv', 'aria-hidden': 'true' }); N.pv = h('div', { hidden: true }, h('div', { cls: 'lab' }, 'On the projector'), h('div', { cls: 'mini' }, N.tv));
  N.new = h('div', { cls: 'body' }, N.say, h('div', { cls: 'add' }, N.addPics, N.addSong, N.addLink), N.pics, N.songs, N.att, N.wait,
    h('label', { cls: 'lab', for: 'note' }, 'Note ', N.left), N.note, N.pv);
  N.go = h('button', { cls: 'big', type: 'button', id: 'send', on: tap(start) }, 'Send');
  N.foot = h('div', { cls: 'foot' }, N.go);
  N.sent = h('div', { cls: 'body', id: 'sent' });
  N.name = h('input', { cls: 'i', id: 'name', maxlength: 20, autocomplete: 'given-name', value: S.name, on: { change: rename } });
  N.list = h('div'); N.room = h('p', { cls: 't' });
  N.phones = h('div', { cls: 'body' }, h('label', { cls: 'lab first', for: 'name' }, 'Your name, as the projector shows it'), N.name, h('div', { cls: 'lab' }, 'Phones that can send'), N.list,
    h('button', { cls: 'plain', type: 'button', id: 'another', on: tap(another) }, 'Add another phone'), h('div', { cls: 'lab' }, `Room on ${NAME}`), N.room,
    h('div', { cls: 'lab' }, 'If this page does not open'), h('p', { cls: 't' }, OFF));
  N.tabs = h('div', { cls: 'tabs' }, [['new', 'New'], ['sent', 'Sent'], ['phones', 'Phones']].map(([k, t]) => h('button', { type: 'button', 'data-t': k, on: tap(() => tab(k)) }, t)));
  N.over = h('div');
  app.replaceChildren(h('div', { cls: 'head' }, N.title, h('b', null, `To ${NAME}`)), N.new, N.sent, N.phones, N.foot, N.tabs, N.over);
  draw();
}

function tab(t) { S.tab = t; S.sheet = null; draw(); if (t !== 'new') look(); }

function draw() {
  if (!S.key || !N.title) return;
  N.title.textContent = { new: 'New message', sent: 'Sent', phones: 'Phones' }[S.tab];
  for (const [k, e] of [['new', N.new], ['new', N.foot], ['sent', N.sent], ['phones', N.phones]]) e.hidden = S.tab !== k;
  for (const b of N.tabs.children) b.setAttribute('aria-pressed', b.dataset.t === S.tab);
  if (S.tab === 'new') drawNew(); else if (S.tab === 'sent') drawSent(); else drawPhones();
  drawSheet();
}

const box = (b, t, more, ok) => h('div', { cls: 'say' + (ok ? ' k' : ''), role: 'status' }, b ? h('b', null, b) : null, t, more);
const same = (e, k) => { if (e.dataset.k === k) return true; e.dataset.k = k; return false; };    // nothing changed: leave it alone

function drawNew() {
  if (!N.new) return;
  const d = S.draft, any = something(d), v = d.play && d.play.kind === 'video';
  const what = S.off ? 'off' : S.notice ? JSON.stringify(S.notice) : S.send ? 'send' : '';
  if (!same(N.say, what)) N.say.replaceChildren(...[
    S.off ? box(`${NAME} does not answer`, `${OFF} Your message stays here while this page is open.`) :
    S.notice ? box(S.notice.b, S.notice.t, S.notice.full ? h('button', { cls: 'plain', type: 'button', on: tap(() => tab('sent')) }, 'Show sent messages') : null, !S.notice.b) :
    S.send ? box('', 'The last message is still on its way.', null, true) : null].filter(Boolean));
  N.addPics.disabled = !!S.busy;
  N.addSong.disabled = N.addLink.disabled = !!d.play || !!S.busy;
  if (!same(N.att, JSON.stringify([d.photos.map(p => p.url), d.play && [d.play.kind, d.play.name, d.play.seconds, d.play.url]]))) {
    const out = (label, f) => h('button', { type: 'button', 'aria-label': label, on: tap(() => { f(); S.notice = null; fits(); drawNew(); }) }, '\u00d7');
    N.att.replaceChildren(...d.photos.map((p, i) => h('div', null, h('img', { alt: '', src: p.url }), out('Take out this photo', () => { URL.revokeObjectURL(p.url); d.photos.splice(i, 1); }))),
      ...(d.play ? [h('div', null, v && d.play.still ? h('img', { alt: '', src: d.play.still.url }) : null, h('span', null, v ? 'Video' + (d.play.seconds ? ', ' + long(d.play.seconds) : '') : d.play.kind === 'song' ? d.play.name : 'YouTube video'), out('Take this out', () => { d.play = null; }))] : []));
  }
  N.wait.hidden = !S.busy; N.wait.textContent = S.busy;
  N.left.textContent = LETTERS - letters(d.note) + ' letters left';
  N.go.disabled = !any || S.off || !!S.busy || !!S.send || !!(S.notice && S.notice.full);
  N.pv.hidden = !any;
  if (any) mini();
}

function typed() {
  let t = N.note.value;
  const l = !S.draft.play && linkIn(t);
  if (l && l.url) { S.draft.play = { kind: 'youtube', url: l.url }; t = t.replace(l.text, '').replace(/\(\)/, '').replace(/[^\S\n]+([.,;!?]|$)/gm, '$1').replace(/ {2,}/g, ' ').trim(); }
  if (letters(t) > LETTERS) t = [...t].slice(0, LETTERS).join('');
  if (t !== N.note.value) N.note.value = t;
  S.draft.note = t;
  drawNew();
}

/** The projector's screen, small. The same rules as in Screens.java. */
function mini() {
  const d = S.draft, pics = d.photos.length ? d.photos : d.play && d.play.still ? [d.play.still] : [], sings = d.play && d.play.kind === 'song', T = 528, room = T - 114 - (sings ? 84 : 0);
  const note = h('div', { cls: 'note' }, h('span', null, d.note.trim()));
  note.style.height = room + 'px';
  N.tv.replaceChildren(note);
  const text = note.firstChild, fit = (most, wide) => {
    note.style.left = (wide ? wide + 68 : 32) + 'px';
    for (let z = most; z >= 36; z -= 2) { note.style.fontSize = z + 'px'; if (text.offsetHeight <= room && note.scrollWidth <= note.clientWidth) return z; }
    return 35;
  };
  let wide = d.play ? 300 : 0, tall = T;
  if (!pics.length) fit(wide ? 72 : 104, wide);
  else {
    let best = 0, z = 0, was = -1;
    for (const most of [800, 720, 640, 560, 480, 400]) {
      const w = Math.max(...pics.map(p => Math.min(most, Math.round(p.w * T / p.h))));
      if (w === was) continue;
      was = w;
      const f = d.note.trim() ? fit(72, w) : 46;
      if (f > z || f < 36) { z = f; best = w; }
      if (f >= 46) break;
    }
    wide = Math.max(160, best);
    tall = Math.max(...pics.map(p => Math.min(T, Math.round(wide * p.h / p.w))));
    fit(72, wide);
  }
  const left = (wide ? wide + 68 : 32) + 'px';
  if (wide) N.tv.append(h('div', { cls: 'pic' + (pics.length ? '' : ' alone'), css: { width: wide + 'px', height: tall + 'px' } }, pics.length ? h('img', { alt: '', src: pics[0].url }) : null,
    d.play && !(sings && pics.length) ? (pics.length ? h('i', null, sign('play', 84)) : sign(sings ? 'note' : 'play', 170)) : null, pics.length > 1 ? h('em', null, '1 of ' + pics.length) : null));
  N.tv.append(h('div', { cls: 'who', css: { left } }, 'From ' + S.name), h('div', { cls: 'when', css: { left } }, 'Today, ' + time(Date.now())));
  if (sings) N.tv.append(h('div', { cls: 'song', css: { left } }, 'Song: ' + d.play.name));
  const at = d.play ? [[24, 576], [612, 300], [932, 316]] : [[24, 816], null, [852, 396]];
  const b = (i, on, ...kids) => h('div', { cls: 'btn' + (on ? ' on' : ''), css: { left: at[i][0] + 'px', width: at[i][1] + 'px' } }, ...kids);
  N.tv.append(b(0, !d.play, sign('thumb', 56), 'Thumbs up', d.play ? null : h('b', null, 'OK')), ...(d.play ? [b(1, true, sign('play', 46), 'Play', h('b', null, 'OK'))] : []), b(2, false, 'Next'));
  N.tv.style.transform = `scale(${N.tv.parentNode.clientWidth / 1280})`;
}
addEventListener('resize', () => { if (N.pv && !N.pv.hidden && S.tab === 'new') mini(); });

const whatIs = m => m.note.replace(/\s+/g, ' ') || (m.play ? m.play.kind === 'song' ? 'Song: ' + m.play.name : m.play.kind === 'youtube' ? 'YouTube video' : 'Video' + (m.play.seconds ? ', ' + long(m.play.seconds) : '') : m.photos === 1 ? 'A photo' : m.photos + ' photos');

function drawSent() {
  const s = S.send, all = [...(S.msgs || []), ...S.extra.filter(x => !(S.msgs || []).some(m => m.id === x.id))];
  const k = JSON.stringify([s && s.meta.id, s && s.broke, S.off, all, S.more, S.msgs === null, day(Date.now())]);
  if (same(N.sent, k)) return;
  N.fill = null;
  const out = [];
  if (s) {
    N.fill = h('i');
    const stop = h('button', { cls: 'plain', type: 'button', id: 'stop', on: tap(() => { back(s); tab('new'); }) }, 'Stop sending');
    out.push(s.broke ? box(s.broke === 'off' ? `${NAME} does not answer` : `${NAME} could not save this`, s.broke === 'off' ? `${OFF} What arrived is kept. Keep this page open: it goes on by itself.` : 'Keep this page open. It tries again by itself.', [h('div', { cls: 'bar' }, N.fill), stop])
      : box('Sending', 'Keep this page open.', [h('div', { cls: 'bar' }, N.fill), stop], true));
  } else if (S.off) out.push(box(`${NAME} does not answer`, `${OFF} New answers show here when it is back.`));
  for (const m of all) {
    const pic = m.photos || m.play && m.play.still, th = h('div', { cls: 'th' });
    if (pic) { const i = h('img', { alt: '', 'data-id': m.id }); th.append(i); small(m, i); if (m.photos > 1) th.append(h('em', null, String(m.photos))); if (m.play && m.play.kind !== 'song') th.append(h('i', null, sign('play', 20))); }
    else th.append(sign(m.play ? m.play.kind === 'song' ? 'note' : 'play' : 'letter', 34));
    const at = m.thumb ? m.thumbAt : m.seenAt, seen = 'Seen' + (at ? ' ' + seenWhen(at) : '');
    out.push(h('div', { cls: 'it' }, th, h('div', { cls: 'x' }, h('p', null, whatIs(m)), h('small', null, `${m.from}, ${when(m.sentAt)}`),
      m.thumb ? h('div', { cls: 'st up' }, sign('thumb', 26, 'Thumbs up'), seen) : m.seen ? h('div', { cls: 'st' }, seen) : h('div', { cls: 'st no' }, 'Not seen yet')),
    h('button', { type: 'button', 'aria-label': 'Remove this message', on: tap(() => sheet('remove', m)) }, sign('dots', 24))));
  }
  if (S.more) out.push(h('button', { cls: 'plain', type: 'button', id: 'older', on: tap(older) }, 'Show older ones'));
  if (!all.length && !s && S.msgs) out.push(h('p', { cls: 'big-t' }, `Nothing sent yet. What you send to ${NAME} shows here, and when it was seen.`));
  const y = N.sent.scrollTop;
  N.sent.replaceChildren(...out);
  N.sent.scrollTop = y;
  if (s) progress(s, s.have);
}

async function older() {
  const all = [...S.msgs, ...S.extra];
  try {
    const r = await ask('GET', '/api/messages?before=' + Math.min(...all.map(m => m.seq)));
    S.extra = [...S.extra, ...r.messages];
    S.more = r.more;
    draw();
  } catch (e) { look(); }
}

function drawPhones() {
  const s = S.state;
  if (document.activeElement !== N.name) N.name.value = S.name;
  if (!s) return;
  const mine = DEVICE === 'Computer' ? 'This computer' : `This ${/iP/.test(DEVICE) ? DEVICE : 'phone'}`;
  if (!same(N.list, JSON.stringify(s.phones.map(p => [p.id, p.name, p.device]))))
    N.list.replaceChildren(...[...s.phones].sort((a, b) => (b.id === s.me) - (a.id === s.me)).map(p => h('div', { cls: 'set' }, h('span', null, p.id === s.me ? mine : `${p.name}, ${p.device}`),
      h('button', { type: 'button', on: tap(() => sheet('phone', p)) }, 'Remove'))));
  N.room.textContent = s.room ? size(s.room) + ' free.' : 'It is full. Remove an old message with a video.';
}

async function rename() {
  const n = N.name.value.trim();
  if (!n || n === S.name) { N.name.value = S.name; return; }
  try { await ask('POST', '/api/me', { name: n }); S.name = n; keep.set('name', n); } catch (e) { N.name.value = S.name; look(); }
}

// ---------------------------------------------------------------- questions, from below

function sheet(k, x) { S.sheet = k ? { k, x } : null; drawSheet(); }
const close = () => sheet(null);

async function another() {
  try { const c = await ask('POST', '/api/code'); sheet('code', c); } catch (e) {
    if (e instanceof No && e.status === 429) sheet('locked', e.body); else look();
  }
}

function drawSheet() {
  const s = S.sheet;
  if (N.over.sheet === s) return;
  N.over.sheet = s;
  if (!s) return N.over.replaceChildren();
  const x = s.x, no = t => h('button', { cls: 'plain', type: 'button', on: tap(close) }, t), done = t => h('button', { cls: 'big', type: 'button', on: tap(close) }, t);
  const act = (t, f) => h('button', { cls: 'plain', type: 'button', id: 'yes', on: tap(async e => {
    e.target.disabled = true;
    try { await f(); close(); draw(); look(); } catch (err) { if (err instanceof No && err.status === 401) return unknown(); close(); look(); }
  }) }, t);
  let c;
  if (s.k === 'song') c = [h('h2', null, 'Song'), h('p', null, 'Pick a sound file or a voice memo from Files.'), h('p', null, 'Songs from Apple Music and Spotify are locked. Send a YouTube link of the song instead.'),
    h('button', { cls: 'big', type: 'button', on: tap(() => N.songs.click()) }, 'Choose a file'), no('Cancel')];
  if (s.k === 'link') {
    const i = h('input', { cls: 'i', id: 'yt', inputmode: 'url', autocomplete: 'off', autocapitalize: 'off', placeholder: 'Paste the link', 'aria-label': 'YouTube link' }), err = h('p', { cls: 'err', hidden: true }, 'That is not a link to a YouTube video.');
    const add = () => { const u = linkIn(i.value).url; if (!u) { err.hidden = false; return; } S.draft.play = { kind: 'youtube', url: u }; close(); drawNew(); };
    i.addEventListener('keydown', e => { if (e.key === 'Enter') add(); });
    c = [h('h2', null, 'YouTube link'), h('p', null, 'In YouTube, tap Share, then Copy link. Paste it here.'), i, err, h('button', { cls: 'big', type: 'button', id: 'add', on: tap(add) }, 'Add'), no('Cancel')];
  }
  if (s.k === 'remove') c = [h('h2', null, 'Remove this message?'), h('p', null, 'It goes from the projector too' + (x.photos === 1 ? ', and its photo leaves the picture frame.' : x.photos ? ', and its photos leave the picture frame.' : '.')),
    act('Remove', async () => { await ask('DELETE', '/api/messages/' + x.id); S.msgs = S.msgs.filter(m => m.id !== x.id); S.extra = S.extra.filter(m => m.id !== x.id); }), done('Keep it')];
  if (s.k === 'phone') {
    const me = S.state && x.id === S.state.me;
    c = [h('h2', null, `Remove ${me ? 'this ' + (DEVICE === 'Computer' ? 'computer' : /iP/.test(DEVICE) ? DEVICE : 'phone') : `${x.name}, ${x.device}`}?`), h('p', null, 'It can no longer send. Its messages stay.' + (me ? ' To connect it again you need new numbers.' : '')),
      act('Remove', async () => { await ask('DELETE', '/api/phones/' + x.id); }), done('Keep it')];
  }
  if (s.k === 'code') c = [h('h2', null, 'Add another phone'), h('p', null, 'It needs Tailscale. On it, open'), h('p', { cls: 'addr' }, location.host), h('p', null, 'and type:'), h('div', { cls: 'code' }, x.code.slice(0, 3) + ' ' + x.code.slice(3)), h('p', null, 'Works for 5 minutes, for one phone.'), done('Done')];
  if (s.k === 'locked') c = [h('h2', null, 'Too many tries'), h('p', null, `Wait ${Math.ceil(x.seconds / 60)} minutes.`), done('Done')];
  N.over.replaceChildren(h('div', { cls: 'sheet', on: { click: e => { if (e.target.classList.contains('sheet')) close(); } } }, h('div', { role: 'dialog', 'aria-modal': 'true' }, c)));
}

// ---------------------------------------------------------------- the first time

function buildFirst() {
  app.replaceChildren(h('div', { cls: 'head' }, h('h1', null, `Messages for ${NAME}`)), h('div', { cls: 'body' }, h('p', { cls: 'big-t' }, 'First put this page on your Home Screen. Then it stays connected.'),
    h('ol', { cls: 'go' }, ['Tap Share.', 'Tap Add to Home Screen, then Add.', `Open ${NAME} from your Home Screen.`].map((t, i) => h('li', null, h('b', null, String(i + 1)), t))),
    h('p', { cls: 'big-t' }, `It works while ${NAME} is switched on.`)),
  h('div', { cls: 'foot last' }, h('button', { cls: 'plain', type: 'button', id: 'stay', on: tap(() => { S.first = false; build(); }) }, 'Go on in this page instead')));
}

function buildPair() {
  const six = h('input', { cls: 'i six', id: 'six', inputmode: 'numeric', maxlength: 7, autocomplete: 'off', placeholder: '000 000' }), name = h('input', { cls: 'i', id: 'name', maxlength: 20, autocomplete: 'given-name', value: S.name }), err = h('p', { cls: 'err', role: 'alert', hidden: true });
  const go = h('button', { cls: 'big', type: 'button', id: 'start' }, 'Start'), digits = () => six.value.replace(/\D/g, '');
  const ready = () => { go.disabled = digits().length !== 6 || !name.value.trim(); };
  const wrong = t => { err.textContent = t; err.hidden = false; };
  six.addEventListener('input', () => { const d = digits().slice(0, 6); six.value = d.length > 3 ? d.slice(0, 3) + ' ' + d.slice(3) : d; err.hidden = true; ready(); });
  name.addEventListener('input', ready);
  go.addEventListener('click', async () => {
    go.disabled = true;
    try {
      const n = name.value.trim(), r = await ask('POST', '/api/pair', { code: digits(), name: n, device: DEVICE });
      keep.set('key', r.key); keep.set('name', n);
      Object.assign(S, { key: r.key, name: n, tab: 'new', off: false });
      build(); look(); later();
    } catch (e) {
      const b = e.body || {};
      wrong(!(e instanceof No) ? `${NAME} does not answer. Is it on?` : e.status === 429 ? `Too many tries. Wait ${Math.ceil(b.seconds / 60)} minutes.`
        : e.status !== 403 ? 'That did not work. Try again.' : b.left ? `Those are not the numbers. ${b.left} ${b.left === 1 ? 'try' : 'tries'} left.` : 'Those numbers are too old. Look for the new ones.');
      ready();
    }
  });
  ready();
  app.replaceChildren(h('div', { cls: 'head' }, h('h1', null, `Messages for ${NAME}`)), h('div', { cls: 'body' }, h('p', { cls: 'big-t' }, 'You do this once on each phone.'),
    h('label', { cls: 'lab', for: 'six' }, 'The 6 numbers on the projector'), six, err, h('p', { cls: 'wait' }, 'They are in Messages on the projector, or on a connected phone: Phones, Add another phone.'),
    h('label', { cls: 'lab', for: 'name' }, 'Your name, as the projector shows it'), name), h('div', { cls: 'foot last' }, go));
}

build();
look();
later();
