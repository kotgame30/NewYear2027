"""Check the grip and both ends of each harpoon line segment in root space."""
import numpy as np
from sculpt import BUTT, BELAY, LEADR, TIP, axis, turn, add


def _point(pose, local):
    scaled = tuple(s * x for s, x in zip(pose[6:9], local))
    return add(pose[:3], turn(axis(pose[3:6]), scaled))


def check_constraints(shots):
    """Validate all samples, including the release and catch boundaries."""
    tol = .001
    names = [f'line_{j}' for j in range(LEADR)]
    worst = 0.
    for key, clip in shots.items():
        frames = clip['frames']
        for i, frame in enumerate(frames):
            shaft = frame['harpoon']
            grip = frame['fist_L']
            held = (key not in ('cast', 'haul', 'recover')
                    or (key == 'cast' and i == 0)
                    or (key == 'recover' and i == len(frames) - 1))
            if held:
                delta = np.subtract(shaft[:6], grip[:6], dtype=float)
                delta[3:] = (delta[3:] + 180.) % 360. - 180.
                assert np.max(np.abs(delta)) <= tol, (key, i, 'grip', delta)
                # The long lever magnifies even a tiny angular mismatch.
                aligned = (*grip[:6], *shaft[6:9])
                tip_error = np.linalg.norm(np.subtract(_point(shaft, TIP), _point(aligned, TIP)))
                assert tip_error <= tol, (key, i, 'tip', tip_error)

            segments = [frame[name] for name in names]
            ends = [_point(shaft, BUTT)] + [_point(p, (0, 1, 0)) for p in segments]
            starts = [p[:3] for p in segments] + [_point(frame['fist_R'], BELAY)]
            gaps = np.linalg.norm(np.subtract(ends, starts), axis=1)
            j = int(np.argmax(gaps))
            assert gaps[j] <= tol, (key, i, 'line joint', j, gaps[j])
            worst = max(worst, gaps[j])
    print(f'Grip and line OK across {len(shots)} clips, largest gap {worst:.7f} rig units')
