import assert from 'node:assert'; import { lean, zeroer } from './lean.mjs';
const empty = { tr: -3, br: -4, tl: -2, bl: -2.9 }, plus = (kg, x = 0, y = 0) => ({ tr: empty.tr + kg / 4 * (1 + x + y), br: empty.br + kg / 4 * (1 + x - y), tl: empty.tl + kg / 4 * (1 - x + y), bl: empty.bl + kg / 4 * (1 - x - y) });
const run = (z, m, ms, t0) => { for (let t = 0; t <= ms; t += 25) z.add(m, t0 + t); };
const z = zeroer(null); run(z, empty, 3000, 0); assert(Math.abs(z.zero.br + 4) < .01, 'learns empty');
assert.equal(lean(empty, z.zero).on, false);
const kid = plus(14); assert.equal(lean(kid, {}).on, false, 'old way missed a 14 kg child'); run(z, kid, 20000, 5000); assert.equal(lean(kid, z.zero).on, true, 'child standing still is kept');
const a = lean(plus(75, .2, -.3), z.zero); assert(Math.abs(a.x - .2) < .005 && Math.abs(a.y + .3) < .005, 'lean is true');
// measured on the real board, 25 Dec: empty before anyone stood on it, and empty afterwards
const d = zeroer({ tr: -3.23, br: -4.23, tl: -2.29, bl: -2.97 }), after = { tr: -2.02, br: -3.69, tl: -1.69, bl: -1.68 }; run(d, after, 3000, 0); assert.deepEqual(lean(after, d.zero).kg.map(Math.abs), [0, 0, 0, 0], 'settled board reads zero');
run(d, { ...after, tl: after.tl + 5 }, 3000, 9000); run(d, after, 3000, 20000); assert.deepEqual(lean(after, d.zero).kg.map(Math.abs), [0, 0, 0, 0], 'recovers after a bag is left on it and taken off');
const w = zeroer(null); run(w, plus(75), 5000, 0); assert.deepEqual(w.zero, {}, 'an adult at start-up is not zeroed');
assert.deepEqual(lean({ tr: 20, br: 16, tl: 13, bl: 11 }), { on: true, x: .2, y: .1, kg: [13, 20, 11, 16] });
console.log('all checks pass');
