"""Work out a par (shots) for each level, by playing it many times.

    python3 par.py <pack.txt> [--write] [--trials N]

A simulated player clears each level again and again with random
bubble colours, picked the way the game picks them (from the colours
still on the board).  It sees the bubble in the launcher and the next
one and may swap them, and aims anywhere it could reach (a spot next to
a bubble, open from the bottom).  Each shot it picks the spot and bubble
that clear the most; with nothing to clear, it puts the bubble next to
the same colour, high up.  The par is the median of its shots: about
what a good player needs, so 3 stars (par or better) takes good play
and some luck, 2 stars (up to par + 50%) is a solid clear.

With --write the pars go into the pack file, as a "# level: par=N" line
before each level (replacing any there); the game reads them from
there.  The rest of the file is kept as it is.
"""
import math
import random
import statistics
import sys

import fblevels as fb

FIELD_ROWS = 12          # rows a bubble can sit in (y = 0..11)
MAX_SHOTS = 300
HUMAN = 1.25           # shots a person needs for each perfect one
MIN_PAR = 3


def spots(x, y):
    return 7 if y % 2 else 8


def all_cells():
    for y in range(FIELD_ROWS):
        for x in range(1 if y % 2 else 0, 8):
            yield (x, y)


CELLS = list(all_cells())
NB = {c: fb.neighbours(*c) for c in CELLS}


def open_spots(g):
    """Empty spots a shot can reach: open to the bottom through empty
    spots, and touching a bubble or the ceiling."""
    start = [c for c in CELLS if c[1] == FIELD_ROWS - 1 and c not in g]
    seen = set(start)
    stack = list(start)
    while stack:
        p = stack.pop()
        for q in NB[p]:
            if q not in g and q not in seen:
                seen.add(q)
                stack.append(q)
    return [c for c in seen
            if c[1] == 0 or any(q in g for q in NB[c])]


def attached(g):
    seen = {k for k in g if k[1] == 0}
    stack = list(seen)
    while stack:
        p = stack.pop()
        for q in NB[p]:
            if q in g and q not in seen:
                seen.add(q)
                stack.append(q)
    return seen


def shoot(g, spot, colour):
    """(bubbles cleared, the board after) for a bubble landing at spot."""
    g2 = dict(g)
    g2[spot] = colour
    comp, stack = {spot}, [spot]
    while stack:
        p = stack.pop()
        for q in NB[p]:
            if q in g2 and q not in comp and g2[q] == colour:
                comp.add(q)
                stack.append(q)
    if len(comp) < 3:
        return 0, g2
    for p in comp:
        del g2[p]
    keep = attached(g2)
    cleared = len(g) + 1 - len(keep)
    return cleared, {k: g2[k] for k in keep}


def draw(g, rng):
    present = sorted(set(g.values()))
    if not present:
        return 0
    return present[rng.randrange(8) % len(present)]


def best_move(g, colour, rng):
    best = None
    for s in open_spots(g):
        cleared, after = shoot(g, s, colour)
        same = sum(1 for q in NB[s] if g.get(q) == colour)
        score = (cleared, same, -s[1], rng.random())
        if (best is None) or (score > best[0]):
            best = (score, after)
    return best


def play(rows, rng):
    g = fb.grid(rows)
    cur, nxt = draw(g, rng), draw(g, rng)
    shots = 0
    while g and shots < MAX_SHOTS:
        a = best_move(g, cur, rng)
        b = best_move(g, nxt, rng) if nxt != cur else None
        shots += 1
        if (b is not None) and (b[0] > a[0]):
            g = b[1]           # swapped: the launcher bubble waits
        else:
            g = a[1]
            cur = nxt
        nxt = draw(g, rng) if g else 0
        if any(y >= FIELD_ROWS - 1 for (_, y) in g):
            shots += 10        # it nearly lost: count it as a poor game
    return shots


def par(rows, trials=40, seed=1):
    rng = random.Random(seed)
    results = [play(rows, rng) for _ in range(trials)]
    # The simulated player aims perfectly; people miss now and then, so
    # par allows a quarter more shots (and never asks for under 3).
    return max(MIN_PAR, math.ceil(statistics.median(results) * HUMAN)), results


def write_pars(path, pars):
    """Put "# level: par=N" before each level, replacing old ones."""
    lines = open(path, encoding="utf-8").read().replace("\r", "").split("\n")
    out, level, in_level = [], 0, False
    pending = []                       # comment lines just before a level
    for line in lines:
        s = line.strip()
        if s.startswith("#"):
            if not (s[1:].strip().startswith("level:") and "par=" in s):
                pending.append(line)
            continue
        if not s:
            in_level = False
            out += pending
            pending = []
            out.append(line)
            continue
        if not in_level:
            in_level = True
            out += pending
            pending = []
            if level < len(pars):
                out.append(f"# level: par={pars[level]}")
            level += 1
        out.append(line)
    out += pending
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(out))


def main(argv):
    path = argv[1]
    trials = int(argv[argv.index("--trials") + 1]) if "--trials" in argv else 40
    levels, names = fb.parse_file(path)
    pars = []
    for i, rows in enumerate(levels):
        p, res = par(rows, trials, seed=1000 + i)
        pars.append(p)
        print(f"{i + 1:3d}  par {p:3d}   (shots {min(res)}-{max(res)})"
              f"  {names[i] or ''}")
    if "--write" in argv:
        write_pars(path, pars)
        print(f"wrote {len(pars)} pars to {path}")


if __name__ == "__main__":
    main(sys.argv)
