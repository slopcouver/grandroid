"""Turns what a Balance Board sends into shares, so a recording never holds anybody's weight.
adb -s <projector> shell getevent -t /dev/input/eventN | python3 test/board-share.py > test/lean-<name>.txt      stop it with Ctrl-C
Each line: seconds, then top right, bottom right, top left, bottom left in thousandths of the usual total. Nothing in kg is written, not even for a moment."""
import re, sys, signal
signal.signal(signal.SIGINT, lambda *a: (_ for _ in ()).throw(KeyboardInterrupt()))
now, rows, first = {}, [], None
try:
    for l in sys.stdin:
        m = re.search(r'\[\s*([\d.]+)\]\s+(?:\S+:\s+)?([0-9a-f]{4}) ([0-9a-f]{4}) ([0-9a-f]{8})', l)
        if not m: continue
        t, kind, code, v = float(m[1]), int(m[2], 16), int(m[3], 16), int(m[4], 16)
        if v >= 1 << 31: v -= 1 << 32
        if kind == 3 and 0x10 <= code <= 0x13: now[code - 0x10] = v
        elif kind == 0 and len(now) == 4: first = t if first is None else first; rows.append((t - first, [now[i] for i in range(4)]))
except KeyboardInterrupt: pass
if len(rows) < 50: sys.exit('Only %d readings: is it the right event number?' % len(rows))
# The empty board is the lowest quiet second; the usual total is the middle of everything well above it.
low = min(range(0, len(rows) - 20), key=lambda i: sum(sum(r[1]) for r in rows[i:i + 20]))
zero = [sum(r[1][k] for r in rows[low:low + 20]) / 20 for k in range(4)]
total = sorted(sum(max(0, r[1][k] - zero[k]) for k in range(4)) for r in rows); top = total[int(len(total) * .95)]; held = [x for x in total if x > top * .5]; usual = held[len(held) // 2]
if usual < 200: sys.exit('Nobody seems to have been on it')
for t, r in rows: print('%.3f %s' % (t, ' '.join('%d' % round((r[k] - zero[k]) / usual * 1000) for k in range(4))))
print('%d readings, %.0f seconds, %.0f a second' % (len(rows), rows[-1][0], len(rows) / max(.1, rows[-1][0])), file=sys.stderr)
