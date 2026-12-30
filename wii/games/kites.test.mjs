import assert from 'node:assert'; import { createGame, pretend, soft, angles, grav, ROUND, W, FLOOR } from './kites.mjs';
let seed = 7; const rand = () => (seed = seed * 16807 % 2147483647) / 2147483647;
assert(soft(3.9) === 0 && soft(-3.9) === 0 && soft(28) === 1 && soft(80) === 1 && soft(-28) === -1);
{ const a = angles(grav(20, -10)); assert(Math.abs(a[0] - 20) < 1 && Math.abs(a[1] + 10) < 1); assert(angles([200, 0, 100]) === null && angles([0, 0, 5]) === null && angles(null) === null); }
// A full round with four pretend players.
for (const n of [1, 2, 4]) { const g = createGame(rand); let t = 0, phases = new Set(), longest = 0;
  while (g.phase !== 'end' && t < 130) { g.step(1 / 60, pretend(n, g, rand)); t += 1 / 60; phases.add(g.phase); for (const p of g.players) { assert(p.x >= 60 && p.x <= W - 60 && p.y >= 80 && p.y <= FLOOR - 90); assert(Number.isFinite(p.tail.at(-1).x)); longest = Math.max(longest, p.tail.length); } }
  assert.equal(g.phase, 'end'); assert.equal(g.players.length, n); assert(g.players.every(p => p.count > 5), 'everyone catches some'); assert.equal(g.total, g.players.reduce((a, p) => a + p.count, 0)); assert(longest <= 41);
  console.log(n, 'players:', g.players.map(p => p.count).join(' '), 'bows,', Math.round(t), 's'); }
const press = (id, ...keys) => [{ id, keys, tilt: null }];
{ // Buttons only, no tilt: right means right.
  const g = createGame(rand); g.step(.02, press(3, 'a')); const x = g.players[0].x; for (let i = 0; i < 60; i++) g.step(.02, press(3, 'right')); assert(g.players[0].x > x + 100); }
{ // Held still with 3 degrees of shaking, the kite stays about where it is.
  const g = createGame(rand); g.step(.02, [{ id: 1, keys: ['a'], tilt: grav(0, 0) }]); const x = g.players[0].x; let far = 0;
  for (let i = 0; i < 1500; i++) { g.step(.02, [{ id: 1, keys: [], tilt: grav(3 * Math.sin(i * .7), 3 * Math.cos(i * .7)) }]); far = Math.max(far, Math.abs(g.players[0].x - x)); } assert(far < 45, 'drifts ' + far); }
{ // Shaking hard moves it no further than holding still.
  const g = createGame(rand); g.step(.02, [{ id: 1, keys: ['a'], tilt: grav(0, 0) }]); const x = g.players[0].x; for (let i = 0; i < 200; i++) g.step(.02, [{ id: 1, keys: [], tilt: [i % 2 ? 300 : -300, 0, 100] }]); assert(Math.abs(g.players[0].x - x) < 45); }
{ // A remote that drops out for 5 s keeps its kite; a fifth player waits; an empty room goes back to the start.
  const g = createGame(rand), all = [0, 1, 2, 3, 4].map(id => ({ id, keys: ['a'], tilt: null })); g.step(.02, all); assert.equal(g.players.length, 4); for (let i = 0; i < 350; i++) g.step(.02, all.map(p => ({ ...p, keys: [] }))); assert.equal(g.phase, 'fly');
  for (let i = 0; i < 250; i++) g.step(.02, all.slice(1).map(p => ({ ...p, keys: [] }))); assert.equal(g.players.length, 4); for (let i = 0; i < 1000; i++) g.step(.02, []); assert.equal(g.phase, 'join'); }
console.log('kites checks pass');
