// Long Tails: the rules, with no drawing, so they can be checked on their own. World is 1280 x 720, y down.
export const W = 1280, H = 720, ROUND = 90, FLOOR = 560;
const R = 180 / Math.PI, clamp = (v, a, b) => Math.max(a, Math.min(b, v));
// Shaking and small wobbles do nothing below 4 degrees, and 28 degrees is already full speed, so nobody has to swing an arm.
export const soft = d => Math.sign(d) * clamp((Math.abs(d) - 4) / 24, 0, 1);
/** Tilt as [roll, pitch] in degrees, right and nose-up positive. Null while shaken or missing: a hard swing is worth nothing.
 *  Signs follow WiiBrew's axes and the Linux driver; TO CHECK on a real remote. */
export function angles(t) {
  if (!t) return null;
  const [x, y, z] = t, g = Math.hypot(x, y, z);
  if (g < 60 || g > 150) return null;
  return [Math.atan2(x, Math.hypot(y, z)) * R, Math.atan2(y, Math.hypot(x, z)) * R];
}
export function createGame(rand = Math.random) {
  const g = { phase: 'join', left: 0, wait: 0, time: 0, players: [], bows: [], caught: [], total: 0 };
  const slot = () => [0, 1, 2, 3].find(i => !g.players.some(p => p.slot === i));
  function join(pad) {
    const s = slot(); if (s === undefined) return;
    const x = 260 + s * 253, y = 330;
    g.players.push({ id: pad.id, slot: s, x, y, vx: 0, vy: 0, count: 0, tail: Array.from({ length: 7 }, (_, i) => ({ x, y: y + 46 + i * 15 })), bows: [],
      rest: null, roll: 0, pitch: 0, gone: 0, aim: [0, 0] });
    g.players.sort((a, b) => a.slot - b.slot);
    if (g.phase === 'join') g.wait = 6;
  }
  // The next bow is offered near whoever has the shortest tail, but never on top of anyone.
  function spawn() {
    const low = g.players.reduce((a, p) => !a || p.count < a.count ? p : a, null); let best = null, score = 1e9;
    for (let i = 0; i < 8; i++) {
      const x = 110 + rand() * (W - 220), y = 100 + rand() * 330, near = Math.min(...g.players.map(p => Math.hypot(p.x - x, p.y - y)), 1e9);
      const v = Math.hypot(low.x - x, low.y - y) + (near < 220 ? 2000 - near : 0) + rand() * 200;
      if (v < score) { score = v; best = { x, y }; }
    }
    g.bows.push({ ...best, hue: Math.floor(rand() * 6), t: rand() * 7, age: 0, dir: rand() < .5 ? -1 : 1 });
  }
  function start() { g.phase = 'fly'; g.left = ROUND; g.total = 0; g.bows = []; for (const p of g.players) { p.count = 0; p.bows = []; p.tail.length = 7; p.rest = null; } }
  g.step = (dt, pads) => {
    dt = Math.min(dt, .05); g.time += dt; g.caught.length = 0;
    for (const pad of pads) if (pad.keys.includes('a') && g.phase !== 'end' && !g.players.some(p => p.id === pad.id)) join(pad);
    for (const p of g.players) {
      const pad = pads.find(a => a.id === p.id); p.gone = pad ? 0 : p.gone + dt;
      let ax = 0, ay = 0;
      if (pad) {
        const k = n => pad.keys.includes(n) ? 1 : 0, a = angles(pad.tilt), e = Math.min(1, dt / .18);
        if (a) { if (!p.rest) { p.rest = a; p.roll = a[0]; p.pitch = a[1]; } p.roll += (a[0] - p.roll) * e; p.pitch += (a[1] - p.pitch) * e; ax = soft(p.roll - p.rest[0]); ay = -soft(p.pitch - p.rest[1]); }
        if (k('left') || k('right')) ax = k('right') - k('left'); if (k('up') || k('down')) ay = k('down') - k('up');
      }
      p.aim = [ax, ay];
      const sway = Math.sin(g.time * .9 + p.slot * 2) * 14, e = Math.min(1, dt * 3);
      p.vx += (ax * 280 + sway - p.vx) * e; p.vy += (ay * 230 + Math.cos(g.time * 1.3 + p.slot) * 10 - p.vy) * e;
      p.x = clamp(p.x + p.vx * dt, 60, W - 60); p.y = clamp(p.y + p.vy * dt, 80, FLOOR - 90);
      let q = { x: p.x, y: p.y + 40 };
      p.tail.forEach((n, i) => { n.x += (Math.sin(g.time * 2.2 - i * .45 + p.slot) * 16 - p.vx * .12) * dt * 2; n.y += 70 * dt;
        const dx = n.x - q.x, dy = n.y - q.y, d = Math.hypot(dx, dy) || 1, s = 15 / d; n.x = q.x + dx * s; n.y = q.y + dy * s; q = n; });
    }
    if (g.phase === 'join') {
      g.players = g.players.filter(p => p.gone < 3);
      if (g.players.length && (g.wait -= dt) <= 0) start();
    } else if (g.phase === 'fly') {
      g.players = g.players.filter(p => p.gone < 15);
      if (!g.players.length) { g.phase = 'join'; return; }
      g.left -= dt; g.next = (g.next || 0) - dt; if (g.bows.length < g.players.length + 2 && g.next <= 0) { spawn(); g.next = 1.1 / g.players.length + .3; }
      const least = Math.min(...g.players.map(p => p.count)), most = Math.max(...g.players.map(p => p.count));
      g.bows = g.bows.filter(b => {
        b.t += dt; b.age += dt; b.x += b.dir * 16 * dt; b.y += Math.sin(b.t) * 8 * dt; if (b.x < 80 || b.x > W - 80) b.dir *= -1;
        for (const p of g.players) if (p.gone < .5 && Math.hypot(p.x - b.x, p.y - b.y) < (p.count === least && most - least > 2 ? 95 : 70)) {   // a little quiet help
          p.count++; g.total++; p.bows.push(b.hue); if (p.tail.length < 40) { const q = p.tail[p.tail.length - 1]; p.tail.push({ x: q.x, y: q.y + 15 }, { x: q.x, y: q.y + 30 }); }
          g.caught.push({ slot: p.slot, x: b.x, y: b.y, hue: b.hue }); return false;
        }
        return true;
      });
      if (g.left <= 0) { g.phase = 'end'; g.wait = 5; g.bows = []; }
    } else { g.wait -= dt; g.players = g.players.filter(p => p.gone < 15); if (!g.players.length) g.phase = 'join'; else if (g.wait <= 0 && pads.some(p => p.keys.includes('a'))) { for (const p of g.players) { p.count = 0; p.bows = []; p.tail.length = 7; p.rest = null; } g.phase = 'join'; g.wait = 4; } }
  };
  return g;
}
/** Pretend remotes for testing: they send the same messages a real one does, with a tilt that wobbles like a hand. */
export function pretend(n, g, rand = Math.random) {
  const now = g.time;
  return Array.from({ length: n }, (_, id) => {
    const p = g.players.find(p => p.id === id), rest = [3, 12];
    if (!p || g.phase !== 'fly') return { id, keys: Math.sin(now * 3 + id) > .8 ? ['a'] : [], tilt: grav(rest[0], rest[1]) };
    const b = g.bows.reduce((a, b) => { const d = Math.hypot(b.x - p.x, b.y - p.y) + ((b.hue + id) % 3) * 120; return !a || d < a.d ? { b, d } : a; }, null);
    const dx = b ? (b.b.x - p.x) / 140 : 0, dy = b ? (b.b.y - p.y) / 140 : 0, w = 2.5 * Math.sin(now * 31 + id);
    return { id, keys: [], tilt: grav(rest[0] + clamp(dx, -1, 1) * (20 + id * 3) + w, rest[1] - clamp(dy, -1, 1) * (20 + id * 3) + w) };
  });
}
export const grav = (roll, pitch) => { const a = Math.sin(roll / R), b = Math.sin(pitch / R); return [a, b, Math.sqrt(Math.max(0, 1 - a * a - b * b))].map(v => Math.round(v * 100)); };
