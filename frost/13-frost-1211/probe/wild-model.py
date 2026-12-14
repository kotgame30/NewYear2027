"""FROST WAR 0.8.0 WildLuck geometry only. Simulates placements, not discoveries.
No terrain, chunk-loading or block entity filters. Retired positions remain in marks.
Synthetic paths and Python RNG. Results describe the model, not server timings.
"""
from math import cos, sin, tau, floor, hypot
from random import Random
from statistics import mean

# Offsets from the map centre. The 16-block grid uses world coordinates.
def ring(t, n, radius, cx=0):
    return [(cx+radius*cos(a), radius*sin(a))
            for i in range(n) for a in [tau*i/n + 1.5*t/max(1, radius)]]

def route(t):
    # Zigzag strip with seven rows, 240 blocks apart. Walk and return.
    t = 11520 - abs(1.5*t % 23040 - 11520)
    row, phase = divmod(t, 1680)
    x = (-720+min(phase, 1440)) * (-1)**int(row)
    z = -720+row*240+max(0, phase-1440)
    return [(x,z)]

def valid(x, z, players, marks):
    if not (3 <= (1680+x)%16 <= 12 and 3 <= (-1576+z)%16 <= 12):
        return False
    if max(abs(x), abs(z)) > 835 or hypot(x,z) < 100:
        return False
    if any(hypot(x-a,z-b)<32 for a,b in players):
        return False
    nearby = 0
    for a,b in marks:
        d = hypot(x-a,z-b)
        if d<32:
            return False
        nearby += d<180
        if nearby>=6:
            return False
    return True

def run(path, seed):
    rng = Random(seed)
    t = 90
    marks, times = [], []
    while t<=10800 and len(marks)<96:
        players = [(x+.5,z+.5) for x,z in path(t)]
        a,b = rng.choice(players)
        for _ in range(64):
            angle = tau*rng.random()
            r = rng.randint(48,88)
            x = floor(a)+floor(cos(angle)*r+.5)
            z = floor(b)+floor(sin(angle)*r+.5)
            if valid(x,z,players,marks):
                marks.append((x,z))
                times.append(t)
                rng.randrange(10)  # luck roll
                t += 90
                break
        else:
            t += 20
    return [sum(t<=end for t in times) for end in (600,3600,7200,10800)]

if __name__ == '__main__':
    paths = {
        'fixed spawn': lambda t: [(0,5)],
        'fixed camp': lambda t: [(480,0)],
        'circle R12': lambda t: ring(t,1,12,480),
        'circle R70': lambda t: ring(t,1,70,480),
        '6 fixed': lambda t: ring(0,6,620),
        'one traveller': route,
        '6 walking': lambda t: ring(t,6,620),
    }
    print('Placements over seeds 0..31, mean [min,max], at 10/60/120/180 min')
    for name,path in paths.items():
        results = [run(path,seed) for seed in range(32)]
        print(name, *(f'{mean(col):.1f} [{min(col)},{max(col)}]' for col in zip(*results)),flush=True)
