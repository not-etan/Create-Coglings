"""Wheels that are really round: eight sides, from four boards across each other, two of them in a joint turned by 45 degrees.

usage: rounder.py <parts.json as packed without any "wheel" lines> <tweaks.json>
Writes one line for each wheel into tweaks.json, which pack.py puts in place of what the kit drew. A box there takes its picture from the kit's box
with the same number, so it stays right when the sheet is packed anew.
"""
import json, sys
T = 0.41421356  # tan 22.5
src, out = sys.argv[1:]
parts = {(p['slot'], p['id']): p for p in json.load(open(src))['all']}
r2 = lambda v: round(v, 3)
old, left = [], 0
def board(i, x, y, z, w, h, d, g):
    """The kit's box number i, drawn out to these sizes along each side, so that all of its picture is on it."""
    size = old[i][5:8]; grow = [(a - b) / 2 for a, b in zip((w, h, d), size)]
    return [i, *(r2(a + b) for a, b in zip((x, y, z), grow)), *size, *(r2(a + g) for a in grow)]
def disc(x, w, r, a, b, g, step=0.014):
    """A plate with eight sides of this radius. a, b: boxes whose pictures the upright and the lying boards take."""
    h = r * T
    return [board(a, x, -r, -h, w, 2 * r, 2 * h, g), board(b, x, -h, -r, w, 2 * h, 2 * r, g - step)]
def start(id, name, side):
    global old, left
    old = next(q for q in parts['legs', id]['parts'] if q['n'] == name)['c']; left = side
    return [[], []]
def spokes(l, a, b, g): # eight of them
    for k in (0, 1): l[k] += [board(i, old[i][2], -old[i][6] / 2, -old[i][7] / 2, *old[i][5:8], g - 0.02 * n - 0.01 * k) for n, i in enumerate((a, b))]
def both(l, *a, **k): # the turned half a little smaller, or its sides lie in those of the other
    l[0] += disc(*a, **k); a = list(a); a[5] -= 0.028; l[1] += disc(*a, **k)
lines = []
def wheel(id, name, l, o=None):
    lines.append(['legs', id, 'wheel', name, o, l[0], l[1]])
for name, side in (('wheel_bright', 0), ('wheel_bleft', 1)):
    l = start('bigsmall', name, side); x = lambda a, w: a if left else -a - w  # a: how far out from the joint
    both(l, x(0, 2), 2, 3.55, 0, 1, 0)                         # rubber
    spokes(l, 3, 4, 0)
    both(l, x(1.25, 1), 1, 1.5, 5, 5, 0)                       # hub
    both(l, x(1.5, 1), 1, 0.9, 6, 7, 0)                        # cap
    wheel('bigsmall', name, l, [2.6 if left else -2.6, 20.4, 2.3])
for name, side in (('wheel_fright', 0), ('wheel_fleft', 1)):
    l = start('bigsmall', name, side); x = lambda a, w: a if left else -a - w
    both(l, x(0, 2), 2, 1.95, 0, 1, 0)
    both(l, x(1.25, 1), 1, 1.05, 2, 2, 0.03)
    wheel('bigsmall', name, l, [2.6 if left else -2.6, 22, -4.2])
for n in ('r1', 'r2', 'l1', 'l2'):
    l = start('tires', 'wheel_' + n, n[0] == 'l')
    both(l, -1, 2, 2.45, 0, 1, 0)
    both(l, 0.15 if left else -1.15, 1, 1.45, 3, 3, -0.01)
    l[0].append(board(4, 0.25 if left else -1.25, -0.5, -0.5, 1, 1, 1, 0.1))
    wheel('tires', 'wheel_' + n, l)
l = start('tire', 'wheel', 0)
both(l, -2, 4, 3.95, 0, 1, 0.012)
spokes(l, 3, 4, 0); both(l, -2.25, 1, 1.5, 5, 5, 0); l[0].append(board(10, -2.5, -1, -1, 1, 2, 2, 0.032))
left = 1
spokes(l, 6, 7, 0); both(l, 1.25, 1, 1.5, 8, 8, 0); l[0].append(board(9, 1.5, -1, -1, 1, 2, 2, 0.032))
wheel('tire', 'wheel', l)
for name, side in (('wheel_right', 0), ('wheel_left', 1)):
    l = start('twowheels', name, side)
    both(l, -0.5, 1, 4, 0, 1, 0.03)
    both(l, -0.3 if left else -0.7, 1, 2.5, 3, 3, 0)
    l[0].append(board(4, -0.15 if left else -0.85, -1, -1, 1, 2, 2, 0))
    wheel('twowheels', name, l)
for name in ('wheel_right', 'wheel_left'): # an iron rim on eight wooden spokes
    l = start('cartwheels', name, name.endswith('left'))
    rim = lambda g: [board(i, *old[i][2:8], old[i][8] + g) for i in range(4)]
    wheel('cartwheels', name, [rim(0) + [board(i, *old[i][2:]) for i in (8, 9, 10)], rim(-0.02) + [board(8, *old[8][2:8], -0.12), board(9, *old[9][2:8], -0.2)]])
was = [t for t in json.load(open(out)) if t[2] != 'wheel']
open(out, 'w').write('[\n' + ',\n'.join(json.dumps(t) for t in was + lines) + '\n]\n')
print(len(lines), 'wheels')
