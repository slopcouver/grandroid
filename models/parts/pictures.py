"""Pictures used on the models. All drawn here in numbers, apart from our own
home-screen and game pictures, which are read from the repository."""
import subprocess
from pathlib import Path
import numpy as np

REPO = Path(__file__).resolve().parents[2]
TMP = REPO / 'models' / 'build'          # thrown away after a build
SCREENS = dict(home=REPO / 'home/screens/home-1-no-photos.png',
               **{g: REPO / f'site/public/img/{g}.webp'
                  for g in ('goose', 'ducks', 'dance', 'owls', 'kites')})


def rgb(h):
    h = h.lstrip('#')
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)


def save(a, name, q=86):
    TMP.mkdir(parents=True, exist_ok=True)
    out = TMP / name
    a = np.clip(a, 0, 255).astype(np.uint8)
    if a.shape[2] == 4:
        subprocess.run(['magick', '-size', f'{a.shape[1]}x{a.shape[0]}', '-depth', '8', 'rgba:-',
                        '-strip', str(out)], input=a.tobytes(), check=True)
    else:
        subprocess.run(['magick', '-size', f'{a.shape[1]}x{a.shape[0]}', '-depth', '8', 'rgb:-',
                        '-strip', '-quality', str(q), str(out)], input=a.tobytes(), check=True)
    return out


def noise(w, h, cells, rng):
    """Soft repeating noise, 0 to 1."""
    cx, cy = cells
    g = rng.random((cy, cx))
    x, y = np.arange(w) / w * cx, np.arange(h) / h * cy
    xi, yi = x.astype(int), y.astype(int)
    fx, fy = x - xi, y - yi
    fx, fy = fx * fx * (3 - 2 * fx), (fy * fy * (3 - 2 * fy))[:, None]
    a = g[yi % cy][:, xi % cx] * (1 - fx) + g[yi % cy][:, (xi + 1) % cx] * fx
    b = g[(yi + 1) % cy][:, xi % cx] * (1 - fx) + g[(yi + 1) % cy][:, (xi + 1) % cx] * fx
    return a * (1 - fy) + b * fy


def floor(n=1024, planks=16):
    """Warm wooden boards; repeats without a seam."""
    rng = np.random.default_rng(7)
    a = np.zeros((n, n, 3))
    pw = n // planks
    base = [rgb('#cfa06a'), rgb('#c4925a'), rgb('#d6aa76'), rgb('#ca9a62')]
    for i in range(planks):
        x0 = i * pw
        cut = int(rng.integers(0, n))
        grain = noise(pw, n, (10, 5), rng) * .6 + noise(pw, n, (28, 9), rng) * .4
        c1, c2 = base[rng.integers(4)], base[rng.integers(4)]
        yy = (np.arange(n) - cut) % n
        c = np.where((yy < n * .55)[:, None], c1, c2)[:, None, :]
        a[:, x0:x0 + pw] = c * (.90 + .16 * grain[..., None])
        a[:, x0:x0 + 2] *= .72
        for e in (0, int(n * .55)):
            r = (cut + e) % n
            a[r:r + 2, x0:x0 + pw] *= .72
    return save(a, 'floor.jpg', 82)


def wallpaper(n=512):
    """Duck-egg paper with small pale sprigs, as on our website drawing."""
    Y, X = np.mgrid[0:n, 0:n] / n * 2
    a = np.ones((n, n, 3)) * rgb('#cfe5dc')
    d = np.full((n, n), 9.)
    for cx, cy in ((.5, .5), (1.5, 1.5)):
        x, y = X - cx, Y - cy
        d = np.minimum(d, np.where(abs(y) < .22, abs(x), 9))
        for low, size in ((.10, .15), (-.03, .11)):
            # little curved leaves either side of the stem
            r = np.hypot(x, y - (low - size))
            d = np.minimum(d, np.where(y > low - size, abs(r - size), 9))
    k = np.clip(1 - (d - .012) / .012, 0, 1)[..., None]
    return save(a * (1 - k * .6) + rgb('#a9cfc2') * k * .6, 'wallpaper.png')


def hills(w, h, name, seed=3, sky=('#9fd0ee', '#fdf1cf'), greens=('#a9cfc2', '#7fb08a', '#94bf62', '#6d9a4a'),
          sun=(.72, .3), sun_col='#efb93c'):
    """Our own simple landscape, for picture frames, the window and blank screens."""
    rng = np.random.default_rng(seed)
    Y, X = np.mgrid[0:h, 0:w] / np.array([h, w]).reshape(2, 1, 1)
    t = np.clip(Y / .7, 0, 1)[..., None]
    a = rgb(sky[0]) * (1 - t) + rgb(sky[1]) * t
    asp = w / h
    r = np.hypot((X - sun[0]) * asp, Y - sun[1])
    k = np.clip((.09 - r) * h / 2, 0, 1)[..., None]
    a = a * (1 - k) + rgb(sun_col) * k
    for i, g in enumerate(greens):
        p = rng.random(4) * 6.28
        line = .52 + i * .12 + .05 * np.sin(X * asp * 3.1 + p[0]) + .025 * np.sin(X * asp * 7 + p[1])
        k = np.clip((Y - line) * h / 1.5, 0, 1)[..., None]
        a = a * (1 - k) + rgb(g) * (1.05 - .18 * np.clip(Y - line, 0, 1)[..., None]) * k
    return save(a, name, 88)


def beam():
    """Soft light: brightest at the lens, fading towards the wall."""
    h, w = 128, 4
    t = np.linspace(1, 0, h)[:, None] * np.ones((1, w))
    a = np.zeros((h, w, 4))
    a[..., :3] = rgb('#fffbe6')
    a[..., 3] = 255 * (.018 + .18 * t ** 2.4)
    return save(a, 'beam.png')


def screen(name, w=1024):
    """One of our own screen pictures, resized for the wall."""
    TMP.mkdir(parents=True, exist_ok=True)
    out = TMP / f'screen-{name}.jpg'
    if not out.exists():
        subprocess.run(['magick', str(SCREENS[name]), '-resize', f'{w}x', '-strip', '-quality', '88', str(out)], check=True)
    return out
