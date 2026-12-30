// Turns four corner weights into a lean, after taking off what the empty board reads.
export const CORNERS = ['tr', 'br', 'tl', 'bl'];
export function lean(m, zero = {}) {
  const [tr, br, tl, bl] = CORNERS.map(k => Math.max(0, m[k] - (zero[k] || 0))), t = tr + br + tl + bl;
  const kg = [tl, tr, bl, br].map(v => Math.round(v * 10) / 10);
  if (t < 8) return { on: false, x: 0, y: 0, kg };
  const r = v => Math.round(Math.max(-1, Math.min(1, v)) * 1000) / 1000;
  return { on: true, x: r((tr + br - tl - bl) / t), y: r((tl + tr - bl - br) / t), kg };
}
// Learns the empty reading: one steady second, each corner within 10 kg of nothing.
// The board settles a few kg differently after people have been on it, so it re-zeroes whenever it is steady
// and under the 8 kg that counts as someone being on. A person over 8 kg is never zeroed away.
export function zeroer(saved) {
  let zero = saved || null, win = [];
  return { get zero() { return zero || {}; },
    add(m, now) {
      win.push({ m, now }); while (now - win[0].now > 1100) win.shift();
      if (now - win[0].now < 1000 || win.length < 15) return false;
      const mean = {}; for (const k of CORNERS) { const v = win.map(w => w.m[k]); if (Math.max(...v) - Math.min(...v) > .4) return false; mean[k] = v.reduce((a, b) => a + b) / v.length; if (Math.abs(mean[k]) > (zero ? 10 : 6)) return false; }
      if (zero && CORNERS.reduce((a, k) => a + Math.max(0, mean[k] - zero[k]), 0) >= 8) return false;
      const first = !zero; zero = mean; win = []; return first ? 'first' : true;
    } };
}
