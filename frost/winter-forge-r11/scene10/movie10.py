"""Capture four real HUD/Atlas scenes using the normal disposable QA client.

    python -B scene10/movie10.py reel 1280 800
    python -B scene10/movie10.py reel --render-only
"""
import argparse
import csv
import os
from pathlib import Path
import re
import subprocess

import run10

ff = Path('E:/NewYear2027/Witch-R3/ffmpeg.exe')
source = Path(__file__).resolve().parent
film = source / 'probe/VolumeFilm.java'
tracks = [f'volume_{kind}_{action}' for kind in ('uncommon', 'rare', 'epic', 'legendary')
          for action in ('get', 'read')]
original_prepare = run10.prepare


def prepare(side, job):
    """Keep the original probe intact and add an independent render-event listener."""
    assert side == 'client'
    env, results, world = original_prepare(side, job)
    # Use the current server's "Иней на стекле" region in the disposable demo world.
    import shutil
    live = run10.lab / 'server/Frost1211/region/r.4.-4.mca'
    copy = world / 'region' / live.name
    assert copy.resolve() == copy and copy.is_relative_to(run10.home) and copy.stat().st_nlink == 1
    assert not copy.samefile(live)
    shutil.copyfile(live, copy)
    assert run10.sha(live) == run10.sha(copy)
    target = env / 'mods' / run10.eye
    assert target.resolve() == target and target.stat().st_nlink == 1
    deps = [target, *(p for p in run10.classpath(env / 'mods') if p.name != target.name and p.is_file())]
    classes = run10.compile_java([film], results / 'film-classes', deps)
    assert 'fw/aware/VolumeFilm.class' in classes
    assert all(k.startswith('fw/aware/VolumeFilm') for k in classes)
    run10.package(target, classes, target)
    info = run10.js(results / 'info.json')
    info.update(tested=run10.sha(target), recorder=run10.sha(film))
    run10.record(results / 'info.json', info)
    return env, results, world


def execute(*args):
    return subprocess.run([str(ff), '-nostdin', '-hide_banner', '-loglevel', 'error', '-xerror', *args],
                          check=True, stdout=subprocess.PIPE, text=True, creationflags=subprocess.CREATE_NO_WINDOW).stdout


def render(folder):
    trace = (folder / 'console.txt').read_text('utf8', 'replace')
    match = re.search(r'FILM10 DONE frames=(\d+) ms=(\d+) busy=(\d+)', trace)
    assert match and 'FILM10 FAIL' not in trace, folder / 'film-encoder.log'
    frames, length, busy = map(int, match.groups())
    with (folder / 'film.csv').open(encoding='utf8', newline='') as stream:
        rows = list(csv.DictReader(stream))
    assert [row['cue'] for row in rows] == tracks
    video = folder / 'frames.mp4'
    output = folder / 'Scene10.mp4'
    assert video.is_file() and not output.exists()
    args = ['-n', '-i', str(video)]
    filters = []
    for i, row in enumerate(rows):
        begin, duration, count, last = (int(row[k]) for k in ('start_ms', 'duration_ms', 'samples', 'last_ms'))
        assert count >= 12 and last > duration * .85 and begin + duration <= length, row
        print(row['cue'], begin, 'ms,', count, 'live samples')
        args += ['-i', str(source / 'cues' / (row['cue'] + '.ogg'))]
        filters.append(f'[{i+1}:a]aresample=48000,aformat=sample_fmts=fltp:channel_layouts=stereo,'
                       f'atrim=duration={duration/1000:.3f},asetpts=PTS-STARTPTS,adelay={begin}:all=1[a{i}]')
    filters.append(''.join(f'[a{i}]' for i in range(len(rows))) +
                   f'amix=inputs={len(rows)}:duration=longest:normalize=0,apad=whole_dur={length/1000:.3f}[mix]')
    execute(*args, '-filter_complex', ';'.join(filters), '-map', '0:v:0', '-map', '[mix]', '-c:v', 'copy',
            '-c:a', 'aac', '-b:a', '192k', '-movflags', '+faststart', '-t', f'{length/1000:.3f}', str(output))
    status = execute('-i', str(output), '-map', '0:v:0', '-map', '0:a:0', '-progress', 'pipe:1', '-f', 'null', '-')
    actual = int(re.findall(r'frame=\s*(\d+)', status)[-1])
    assert actual == frames and abs(actual / 30 - length / 1000) < .035, (actual, frames, length)
    print('Verified', output, actual, 'frames,', length, 'ms, busy callbacks', busy)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('job')
    parser.add_argument('width', nargs='?', type=int, default=1280)
    parser.add_argument('height', nargs='?', type=int, default=800)
    parser.add_argument('--render-only', action='store_true')
    args = parser.parse_args()
    assert re.fullmatch('[a-zA-Z0-9_]{1,48}', args.job)
    assert run10.work == Path('D:/NewYear2027-ForgeLab/R11/Scene10')
    folder = run10.work / 'runs' / args.job
    assert folder.resolve() == folder and ff.is_file()
    assert all((source / 'cues' / (cue + '.ogg')).is_file() for cue in tracks)
    if not args.render_only:
        os.environ['SCENE_FFMPEG'] = str(ff)
        run10.prepare = prepare
        try:
            run10.client(args.job, args.width, args.height)
        finally:
            run10.prepare = original_prepare
    render(folder)


if __name__ == '__main__':
    main()
