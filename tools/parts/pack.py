"""Packs the parts of the modular Coglings, and the complete looks drawn with the same kit, into one small sheet.

usage: pack.py <folder of the kit's export> <folder of whole.json> <kept.json> <repository> [<folder of a later export> ...]
Parts of a later export have "z_" before their id there. Their pictures go below all that is on the sheet already, so nothing moves.
Writes assets/create_coglings/cogling/parts.json (shapes) and the sheets parts.png, parts_paint.png and parts_eyes.png.
parts.png holds the sheet nine times, one below the other: as drawn, then once in each metal of net.coglings.Build.Metal.
"""
import json, os, sys, numpy as np
from PIL import Image
mixdir, wholedir, kept, repo, *later = sys.argv[1:]
RES = repo + '/src/main/resources/assets/create_coglings/'
W = 512
METALS = ['602f24 c98f4f fff0a8', '4f2418 b85532 f9b7a2', '1f4a44 4f9c88 bfe8d2', '3c3f3e 82878a b9c1b9', '3d4652 8f9bab e6eef6', '16171b 42454e 8f95a0', '9a8558 dccda6 fffdf4', '2a1a0d 6a4c2c b58c58']
rgb = lambda h: np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)
load = lambda p: np.array(Image.open(p).convert('RGBA'))
mix = json.load(open(mixdir + '/mix.json')); mc, mf = load(mixdir + '/col.png'), load(mixdir + '/flag.png')
whole = json.load(open(wholedir + '/whole.json')); wc, wf = load(wholedir + '/whole-col.png'), load(wholedir + '/whole-flag.png')
keep = json.load(open(kept)); tweaks = json.load(open(os.path.join(os.path.dirname(kept), 'tweaks.json')))
sheets, drawn = {}, {}; order = []; group = {} # group: 0 what was on the sheet first, then one for each later export
for p in mix['parts']: drawn[p['slot'], p['id']] = p; sheets[id(p)] = (mc, mf); group[id(p)] = 0
for p in whole: sheets[id(p)] = (wc, wf); group[id(p)] = 0
for n, folder in enumerate(later):
    more = json.load(open(folder + '/mix.json')); order.append(more); im = load(folder + '/col.png'), load(folder + '/flag.png')
    for p in more['parts']:
        if p['id'][:2] != 'z_': continue
        p['id'] = p['id'][2:]; group[id(p)] = n + 1; sheets[id(p)] = im; drawn.setdefault((p['slot'], p['id']), p)
parts = [drawn[s, i] for s in ('head', 'torso', 'legs', 'arms') for i in keep[s]]
blobs = {}; todo = []; rank = {}
for p in sorted(parts + whole, key=lambda p: group[id(p)]):
    C, F = sheets[id(p)]
    rects = sorted({(c[0], c[1], c[0] + 2 * (c[5] + c[7]), c[1] + c[6] + c[7]) for q in p['p'] for c in q['c']})
    groups = [list(r) for r in rects]; again = True
    while again: # whatever overlaps on the sheet stays together
        again = False
        for i in range(len(groups)):
            for j in range(i + 1, len(groups)):
                a, b = groups[i], groups[j]
                if a[0] < b[2] and b[0] < a[2] and a[1] < b[3] and b[1] < a[3]:
                    groups[i] = [min(a[0], b[0]), min(a[1], b[1]), max(a[2], b[2]), max(a[3], b[3])]; del groups[j]; again = True; break
            if again: break
    for g in groups:
        x0, y0, x1, y1 = g; c, f = C[y0:y1, x0:x1].copy(), F[y0:y1, x0:x1].copy(); c[c[..., 3] < 26] = 0; f[c[..., 3] == 0] = 0; c[c[..., 3] > 0, 3] = 255
        key = (c.shape, c.tobytes(), f[..., :3].tobytes()); blobs.setdefault(key, [c, f, None]); rank.setdefault(key, group[id(p)]); todo.append((p, g, key))
x = y = row = last = 0
for k, b in sorted(blobs.items(), key=lambda e: (rank[e[0]], -e[0][0][0], -e[0][0][1])): # rows of falling height
    h, w = b[0].shape[:2]
    if x + w > W or rank[k] != last: x = 0; y += row; row = 0; last = rank[k]
    b[2] = (x, y); x += w; row = max(row, h)
H = y + row
col = np.zeros((H, W, 4), np.uint8); flag = np.zeros((H, W, 4), np.uint8)
for c, f, (x, y) in blobs.values(): col[y:y + c.shape[0], x:x + c.shape[1]] = c; flag[y:y + c.shape[0], x:x + c.shape[1]] = f
on = col[..., 3] > 0; dye = on & (flag[..., 0] > 127); glow = on & (flag[..., 1] > 127); metal = on & ~dye & (flag[..., 2] > 0); t = flag[..., 2:3] / 255.
bands = [col]
for m in METALS:
    a, b, c = map(rgb, m.split()); k = np.where(t < .5, a + (b - a) * 2 * t, b + (c - b) * (2 * t - 1)); o = col.copy(); o[metal, :3] = np.round(k[metal]); bands.append(o)
blank = np.zeros_like(col); paint, eyes = blank.copy(), blank.copy(); paint[dye] = col[dye]; eyes[glow] = col[glow]
for n, im in (('parts', np.concatenate(bands)), ('parts_paint', paint), ('parts_eyes', eyes)): Image.fromarray(im).save(RES + 'textures/entity/cogling/' + n + '.png', optimize=True)
where = {}
for p, g, key in todo: where.setdefault(id(p), []).append((g, blobs[key][2]))
def eye(p): # the middle of the right eye and half its width, from the glowing pixels on the front of the head
    px = []
    for q in p['p']:
        if q['n'] != 'head': continue
        C, F = sheets[id(p)]
        for u, v, x, y, z, w, h, d, k in q['c']:
            for i in range(w):
                for j in range(h):
                    if F[v + d + j, u + d + i, 1] > 127 and C[v + d + j, u + d + i, 3] > 25: px.append((x + i + .5, y + j + .5, z - k))
    if not px: return None
    front = min(z for _, _, z in px); px = [(a, b) for a, b, z in px if z < front + 2]; xs = sorted({round(a, 3) for a, _ in px}); runs = [[xs[0]]]
    for a in xs[1:]: runs[-1].append(a) if a - runs[-1][-1] < 1.05 else runs.append([a])
    right = [(a, b) for a, b in px if round(a, 3) in runs[0]]
    x = (min(a for a, _ in right) + max(a for a, _ in right)) / 2; y = (min(b for _, b in right) + max(b for _, b in right)) / 2; r = (max(a for a, _ in right) - min(a for a, _ in right) + 1) / 2
    return [round(x, 2), round(y, 2), round(front, 2), round(r, 2)]
for p in parts:
    for q in p['p']:
        if q['n'] == 'collar' and p['id'] in ('glass', 'overcoat'): q['n'] = 'neckband'
num = lambda v: int(v) if float(v).is_integer() else v
out = {'width': W, 'height': H}; lines = []
for p in parts + whole:
    e = {'slot': p['slot'], 'id': p['id']}
    if p['j']: e['joint'] = p['j']
    if p.get('lift'): e['lift'] = p['lift']
    if 'hat' in p and p['hat'][1]: e['hat'] = p['hat']
    e['parts'] = []
    for q in p['p']:
        r = {'n': q['n']}
        if q['p']: r['p'] = q['p']
        r['o'] = [num(v) for v in q['o']]
        if any(q['r']): r['r'] = [num(v) for v in q['r']]
        if q.get('a'): r['a'] = [[a['d'], a['ax'], a['k']] for a in q['a']]; assert all(a['m'] == 'spin' for a in q['a'])
        r['c'] = []
        for c in q['c']:
            g, at = next((g, at) for g, at in where[id(p)] if g[0] <= c[0] and g[1] <= c[1] and c[0] + 2 * (c[5] + c[7]) <= g[2] and c[1] + c[6] + c[7] <= g[3])
            r['c'].append([c[0] - g[0] + at[0], c[1] - g[1] + at[1]] + [num(v) for v in c[2:]])
        e['parts'].append(r)
    for t in tweaks: # found while looking at every part in every pose, after the kit had drawn them
        if t[:2] != [e['slot'], e['id']]: continue
        if t[2] == 'hat': e['hat'] = t[3]
        elif t[2] == 'wheel': # by rounder.py
            i, q = next((i, q) for i, q in enumerate(e['parts']) if q['n'] == t[3]); old = q['c']
            boxes = lambda l: [old[b[0]][:2] + b[1:] for b in l]
            q['c'] = boxes(t[5]); q['o'] = t[4] or q['o']
            e['parts'].insert(i + 1, {'n': q['n'] + '_turned', 'p': q['n'], 'o': [0, 0, 0], 'r': [45, 0, 0], 'c': boxes(t[6])})
        elif t[3] == 'o': e['parts'][t[2]]['o'] = t[4]
        else:
            box = e['parts'][t[2]]['c'][t[4]]; assert box[2:] == t[5], (e['id'], box, 'was drawn anew: take its line out of tweaks.json'); box[2:] = t[6]
    lines.append(json.dumps(e, separators=(',', ':')))
os.makedirs(RES + 'cogling', exist_ok=True)
open(RES + 'cogling/parts.json', 'w').write('{"width":%d,"height":%d,"all":[\n' % (W, H) + ',\n'.join(lines) + '\n]}\n')
print(len(parts), 'parts', len(blobs), 'pieces, sheet', W, 'x', H, 'dye', dye.sum(), 'glow', glow.sum(), 'metal', metal.sum())
