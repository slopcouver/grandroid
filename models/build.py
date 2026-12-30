#!/usr/bin/env python3
"""Rebuilds everything in this folder.

  python3 models/build.py            models, .glb files, catalogue, all pictures and the film
  python3 models/build.py --models   models, .glb files, item pictures and catalogue only
  python3 models/build.py --views    the big pictures only, from library.blend
  python3 models/build.py --film     the film only
  python3 models/build.py --check    only check the .glb files
"""
import shutil
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

HERE = Path(__file__).resolve().parent
BLENDER = shutil.which('blender') or '/Applications/Blender.app/Contents/MacOS/Blender'
TMP = HERE / 'build'
VIEWS = {
    'Wide room': 'wide-room', 'Seated player': 'seated-player', 'On the board': 'balance-board-game',
    'Projector close-up': 'projector-close-up', 'Line-up': 'equipment-line-up',
    'Remote in hand': 'remote-in-hand', 'Feet on the board': 'feet-on-the-board',
}
FRAMES = 168


def blender(*args, show=('Error', 'CHECK', 'BUILT', 'Traceback', '  File')):
    r = subprocess.run([BLENDER, '-b', *map(str, args)], capture_output=True, text=True)
    for line in (r.stdout + r.stderr).splitlines():
        if line.startswith(show):
            print(line, flush=True)
    if r.returncode or 'Traceback' in r.stdout + r.stderr:
        sys.exit('Blender stopped with a problem.')


def models():
    shutil.rmtree(TMP, ignore_errors=True)
    blender('--factory-startup', '--python-exit-code', 1, '-P', HERE / 'make.py')


def view(cam):
    blender(HERE / 'library.blend', '--python-exit-code', 1, '-P', HERE / 'render.py', '--',
            '--camera', cam, '--out', HERE / 'renders' / (VIEWS[cam] + '.jpg'), '--samples', 256)


def views():
    with ThreadPoolExecutor(2) as pool:
        list(pool.map(view, VIEWS))


def film():
    out = TMP / 'film'
    shutil.rmtree(out, ignore_errors=True)
    half = FRAMES // 2
    with ThreadPoolExecutor(2) as pool:
        list(pool.map(lambda fr: blender(HERE / 'library.blend', '--python-exit-code', 1, '-P', HERE / 'render.py', '--',
                                         '--camera', 'Moving camera', '--frames', fr, '--out', out, '--size', '1280x720', '--samples', 48),
                      (f'1-{half}', f'{half + 1}-{FRAMES}')))
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-framerate', '24', '-i', str(out / 'f%04d.jpg'),
                    '-c:v', 'libx264', '-crf', '20', '-preset', 'slow', '-pix_fmt', 'yuv420p', '-movflags', '+faststart',
                    '-map_metadata', '-1', str(HERE / 'renders/room-camera-move.mp4')], check=True)


def check():
    blender('--factory-startup', '--python-exit-code', 1, '-P', HERE / 'check.py')


if __name__ == '__main__':
    want = sys.argv[1:]
    if not want or '--models' in want:
        models()
        check()
    if not want or '--views' in want:
        views()
    if not want or '--film' in want:
        film()
    if '--check' in want:
        check()
    shutil.rmtree(TMP, ignore_errors=True)
    print('Done.')
