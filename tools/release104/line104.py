#!/usr/bin/env python3
"""Regenerate the two-way road sections for the placement editor.

Python 3.11+, NumPy and SciPy. Stop rows are east, south, height, heading.
Guide pairs are east, south. Vertical knots are distances along the centreline
and absolute height. Each output CSV starts at its own bay. Use --world with
an unpacked 1.0.4 world to recover the original floating-point grid (nbtlib).
"""
import argparse
import json
from pathlib import Path

import numpy as np
from scipy import ndimage as ndi
from scipy import interpolate as ip


ARM = 19.5
AXES = {'N': [0, -1], 'E': [1, 0], 'W': [-1, 0], 'S': [0, 1]}
NAMES = ['square', 'pine', 'harbor', 'mine']


def distance(points):
    segments = np.linalg.norm(np.diff(points, axis=0), axis=1)
    return np.r_[0, np.cumsum(segments)]


def heading(points):
    slope = np.gradient(points, axis=0)
    return np.unwrap(np.arctan2(-slope[:, 0], -slope[:, 1])) * 180 / np.pi


class Road:
    def __init__(self, source, origin):
        data = json.loads(source.read_text('utf-8-sig'))
        self.stops, self.guides, self.knots = (data[key] for key in ('stops', 'guides', 'knots'))
        if data['names'] != NAMES or len(self.stops) != 5:
            raise ValueError('Expected four legs with five stops')
        if len(self.guides) != 4 or len(self.knots) != 4:
            raise ValueError('Missing horizontal or vertical section')
        for section in self.knots:
            if np.any(np.diff(np.asarray(section)[:, 0]) <= 0):
                raise ValueError('Non-monotone grade stations')
        # Evaluating the spline in the source grid preserves the sign of
        # tiny tangents on straight sections (notably -180 vs +180).
        for p in self.stops + [pair for guide in self.guides for pair in guide]:
            p[0] += origin[0]
            p[1] += origin[1]

    def axis(self, i):
        return np.array(AXES[self.stops[i][3]], float)

    def at(self, i, along, lateral):
        u, v = self.axis(i)
        centre = np.array(self.stops[i][:2])
        return centre + np.array([along * u - lateral * v, along * v + lateral * u]).T

    def axis_curve(self, i):
        points = np.vstack([self.at(i, ARM, -8), np.array(self.guides[i], float), self.at(i+1, -ARM, -8)])
        grid = distance(points)
        tangents = ((1, self.axis(i)), (1, self.axis(i+1)))
        curve = ip.CubicSpline(grid, points, bc_type=tangents)
        dense = np.linspace(0, grid[-1], len(points) * 100)
        arc = distance(curve(dense))
        stations = np.linspace(0., arc[-1], round(arc[-1] * 8) + 1)
        return stations, curve(np.interp(stations, arc, dense))

    def elevation(self, i, length, stations):
        first, last = self.stops[i][2], self.stops[i+1][2]
        finish = length + ARM
        knots = np.array([[-ARM, first], *self.knots[i], [finish-10, last], [finish, last]])
        if np.any(np.diff(knots[:, 0]) <= 0):
            raise ValueError('Vertical stations outside this leg')
        grid = np.arange(-ARM-11, finish+11, .125)
        heights = ndi.gaussian_filter1d(np.interp(grid, knots[:, 0], knots[:, 1]), 2.35 / .125)
        result = np.interp(stations, grid, heights)
        result[:22], result[-22:] = first, last
        return result

    def branch(self, i, side, reverse):
        # Both directions share the same seat positions and heading at a bay.
        # The return line loops back on itself before joining the central track.
        if reverse:
            angle = np.linspace(0, np.pi, 103)
            along = np.r_[np.linspace(0, -4, 33)[:-1], -4-4*np.sin(angle)[:-1], np.linspace(-4, ARM, 189)]
            across = np.r_[np.zeros(32), -4+4*np.cos(angle)[:-1], np.full(189, -8.)]
        else:
            along = np.linspace(0, ARM, 157)
            t = np.clip((along-4) / (ARM-4), 0, 1)
            across = -8 * t**3 * (10 + t * (6*t - 15))
        return self.at(i, along*side, across), np.clip(along, 0, ARM)

    def leg(self, i, reverse):
        arc, centre = self.axis_curve(i)
        start, depart = self.branch(i, 1, reverse)
        end, approach = self.branch(i+1, -1, reverse)
        track = np.vstack((start[:-1], centre, end[-2::-1]))
        stations = np.r_[depart[:-1]-ARM, arc, arc[-1]+ARM-approach[-2::-1]]
        heights = self.elevation(i, arc[-1], stations)
        points = np.c_[track[:, 0], heights, track[:, 1]]
        if reverse:
            points = points[::-1]
        return distance(points), points, heading(points[:, [0, 2]])

    def export(self, i, folder):
        d1, outward, first = self.leg(i, False)
        d2, back, second = self.leg(i, True)
        joint = len(outward) - 1
        points = np.vstack((outward[:-1], back))
        arc = np.r_[d1[:-1], d2+d1[-1]]
        angles = (np.r_[first[:-1], second]+180) % 360 - 180
        changes = (np.diff(angles)+180) % 360 - 180
        curvature = float(np.max(abs(changes) / np.diff(arc)))
        rows = ['# metres,x,y,z,yaw,stop   1=home 2=second']
        for k, (t, p, yaw) in enumerate(zip(arc, points, angles)):
            x, y, z = p - points[0]
            mark = 1 if k == 0 else 2 if k == joint else 0
            if mark or k == len(points)-1:
                if abs(yaw/90-round(yaw/90)) >= 1e-4 or max(abs(v-round(v)) for v in (x, y, z)) >= 1e-5:
                    raise ValueError('Bay not aligned to the placement grid')
            rows.append(f'{t:.5f},{x+.5:.5f},{y:.5f},{z+.5:.5f},{yaw:.4f},{mark}')
        data = '\n'.join(rows) + '\n'
        if len(points) >= 12000 or len(data.encode()) > 1000000 or arc[-1] >= 1600 or curvature >= 18:
            raise ValueError('Survey exceeds the limits of the placement reader')
        path = folder / (NAMES[i] + '.csv')
        path.write_text(data, encoding='utf8', newline='\n')
        print(path.name, len(points), round(float(d1[-1]), 2), round(float(d2[-1]), 2))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--survey', type=Path, default=Path(__file__).parent / 'roads' / 'survey.json')
    parser.add_argument('--world', type=Path)
    parser.add_argument('--out', type=Path, required=True)
    args = parser.parse_args()
    origin = (0, 0)
    if args.world:
        import nbtlib
        from mapcheck104 import SITES, point
        registry = nbtlib.load(args.world / SITES)
        x, _, z = point(registry['sites']['foma.route']['anchor'])
        origin = (x, z)
    road = Road(args.survey, origin)
    args.out.mkdir(parents=True, exist_ok=False)
    for i in range(len(NAMES)):
        road.export(i, args.out)


if __name__ == '__main__':
    main()
