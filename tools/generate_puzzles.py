#!/usr/bin/env python3
"""Generate the bundled Sudoku puzzle packs.

Writes app/src/main/assets/puzzles/{easy,medium,hard,expert}.txt.
Each line is `<puzzle>,<solution>` with 81 digits each ('0' = empty cell).

Every puzzle has exactly one solution and is graded by the human
techniques needed to solve it:

  easy    singles only, 38-42 clues
  medium  singles only, 30-34 clues
  hard    needs locked candidates / naked & hidden subsets (no fish)
  expert  needs X-Wing / Swordfish or something beyond our logic solver

Usage: python3 tools/generate_puzzles.py [--count 1000] [--seed 2026]
The output is deterministic for a given seed and count.
"""
import argparse
import os
import random
import sys
from multiprocessing import Pool

ALL = 0x1FF
ROW = [i // 9 for i in range(81)]
COL = [i % 9 for i in range(81)]
BOX = [(i // 27) * 3 + (i % 9) // 3 for i in range(81)]
UNITS = [[r * 9 + c for c in range(9)] for r in range(9)] + \
        [[r * 9 + c for r in range(9)] for c in range(9)] + \
        [[(b // 3) * 27 + (b % 3) * 3 + (k // 3) * 9 + k % 3 for k in range(9)] for b in range(9)]
PEERS = [sorted({j for u in UNITS if i in u for j in u} - {i}) for i in range(81)]
POP = [bin(m).count("1") for m in range(512)]
BITS = [[d for d in range(9) if m >> d & 1] for m in range(512)]


# ---------------------------------------------------------------- solver ----

def count_solutions(grid, limit=2, rng=None, out=None):
    """Count solutions (up to `limit`). grid: list of 81 ints 0..9."""
    rows, cols, boxes = [0] * 9, [0] * 9, [0] * 9
    g = list(grid)
    empties = []
    for i, v in enumerate(g):
        if v:
            b = 1 << (v - 1)
            if rows[ROW[i]] & b or cols[COL[i]] & b or boxes[BOX[i]] & b:
                return 0
            rows[ROW[i]] |= b
            cols[COL[i]] |= b
            boxes[BOX[i]] |= b
        else:
            empties.append(i)
    found = 0

    def rec(n):
        nonlocal found
        if n == len(empties):
            found += 1
            if out is not None and not out:
                out.extend(g)
            return found >= limit
        best, best_mask, best_cnt = -1, 0, 10
        for k in range(n, len(empties)):
            i = empties[k]
            m = ALL & ~(rows[ROW[i]] | cols[COL[i]] | boxes[BOX[i]])
            c = POP[m]
            if c < best_cnt:
                best, best_mask, best_cnt = k, m, c
                if c <= 1:
                    break
        if best_cnt == 0:
            return False
        empties[n], empties[best] = empties[best], empties[n]
        i = empties[n]
        digits = BITS[best_mask]
        if rng is not None:
            digits = digits[:]
            rng.shuffle(digits)
        r, c, bx = ROW[i], COL[i], BOX[i]
        for d in digits:
            b = 1 << d
            rows[r] |= b; cols[c] |= b; boxes[bx] |= b
            g[i] = d + 1
            if rec(n + 1):
                return True
            rows[r] ^= b; cols[c] ^= b; boxes[bx] ^= b
        g[i] = 0
        empties[n], empties[best] = empties[best], empties[n]
        return False

    rec(0)
    return found


def random_solution(rng):
    out = []
    count_solutions([0] * 81, limit=1, rng=rng, out=out)
    return out


# ---------------------------------------------------------------- grader ----

class Logic:
    """Human-style solver. Returns the hardest technique tier used."""

    def __init__(self, grid):
        self.g = list(grid)
        self.cand = [0] * 81
        for i in range(81):
            if not self.g[i]:
                used = 0
                for p in PEERS[i]:
                    if self.g[p]:
                        used |= 1 << (self.g[p] - 1)
                self.cand[i] = ALL & ~used

    def place(self, i, d):
        self.g[i] = d + 1
        self.cand[i] = 0
        b = ~(1 << d)
        for p in PEERS[i]:
            self.cand[p] &= b

    def singles(self):
        progress = False
        for i in range(81):
            if not self.g[i] and POP[self.cand[i]] == 1:
                self.place(i, BITS[self.cand[i]][0])
                progress = True
        for u in UNITS:
            for d in range(9):
                b = 1 << d
                spots = [i for i in u if self.cand[i] & b]
                if len(spots) == 1 and not self.g[spots[0]]:
                    self.place(spots[0], d)
                    progress = True
        return progress

    def locked_candidates(self):
        progress = False
        for bi in range(9):
            box = UNITS[18 + bi]
            for d in range(9):
                b = 1 << d
                spots = [i for i in box if self.cand[i] & b]
                if len(spots) < 2:
                    continue
                for line_of, base in ((ROW, 0), (COL, 9)):
                    lines = {line_of[i] for i in spots}
                    if len(lines) == 1:
                        for j in UNITS[base + lines.pop()]:
                            if BOX[j] != bi and self.cand[j] & b:
                                self.cand[j] &= ~b
                                progress = True
        for ui in range(18):
            line = UNITS[ui]
            for d in range(9):
                b = 1 << d
                spots = [i for i in line if self.cand[i] & b]
                if len(spots) < 2:
                    continue
                boxes = {BOX[i] for i in spots}
                if len(boxes) == 1:
                    for j in UNITS[18 + boxes.pop()]:
                        if j not in line and self.cand[j] & b:
                            self.cand[j] &= ~b
                            progress = True
        return progress

    def subsets(self):
        from itertools import combinations
        progress = False
        for u in UNITS:
            empty = [i for i in u if not self.g[i]]
            for size in (2, 3):
                if len(empty) <= size:
                    continue
                # naked
                for combo in combinations(empty, size):
                    m = 0
                    for i in combo:
                        m |= self.cand[i]
                    if POP[m] == size:
                        for j in empty:
                            if j not in combo and self.cand[j] & m:
                                self.cand[j] &= ~m
                                progress = True
                # hidden
                digits = [d for d in range(9) if any(self.cand[i] >> d & 1 for i in empty)]
                for combo in combinations(digits, size):
                    m = 0
                    for d in combo:
                        m |= 1 << d
                    cells = [i for i in empty if self.cand[i] & m]
                    if len(cells) == size:
                        for i in cells:
                            if self.cand[i] & ~m:
                                self.cand[i] &= m
                                progress = True
        return progress

    def fish(self):
        from itertools import combinations
        progress = False
        for size in (2, 3):
            for d in range(9):
                b = 1 << d
                for base, cover in ((0, 9), (9, 0)):
                    lines = []
                    for li in range(9):
                        pos = [k for k, i in enumerate(UNITS[base + li]) if self.cand[i] & b]
                        if 2 <= len(pos) <= size:
                            lines.append((li, pos))
                    for combo in combinations(lines, size):
                        covered = set()
                        for _, pos in combo:
                            covered.update(pos)
                        if len(covered) != size:
                            continue
                        base_lines = {li for li, _ in combo}
                        for ci in covered:
                            for k, j in enumerate(UNITS[cover + ci]):
                                if k not in base_lines and self.cand[j] & b:
                                    self.cand[j] &= ~b
                                    progress = True
        return progress

    def solve(self):
        """Returns tier: 1 singles, 2 subsets/locked, 3 fish, 4 unsolved."""
        tier = 1
        while 0 in self.g:
            if self.singles():
                continue
            if self.locked_candidates() or self.subsets():
                tier = max(tier, 2)
                continue
            if self.fish():
                tier = max(tier, 3)
                continue
            return 4
        return tier


def grade(puzzle):
    return Logic(puzzle).solve()


# ------------------------------------------------------------- generator ----

def dig(solution, rng, min_clues, symmetric, max_tier):
    """Remove clues while keeping a unique solution (and tier <= max_tier)."""
    puzzle = list(solution)
    order = list(range(81))
    rng.shuffle(order)
    clues = 81
    for i in order:
        if clues <= min_clues:
            break
        if not puzzle[i]:
            continue
        pair = {i, 80 - i} if symmetric else {i}
        if clues - len(pair) < min_clues and len(pair) > 1:
            pair = {i}
        saved = {j: puzzle[j] for j in pair}
        for j in pair:
            puzzle[j] = 0
        ok = count_solutions(puzzle, 2) == 1
        if ok and max_tier is not None:
            ok = grade(puzzle) <= max_tier
        if ok:
            clues -= len(pair)
        else:
            for j, v in saved.items():
                puzzle[j] = v
    return puzzle, clues


SPEC = {
    # name: (clue range, wanted tiers, symmetric)
    "easy": ((38, 42), {1}, True),
    "medium": ((30, 34), {1}, True),
    "hard": ((0, 81), {2}, True),
    "expert": ((0, 81), {3, 4}, True),
}


def make_one(args):
    level, seed = args
    rng = random.Random(seed)
    (lo, hi), tiers, symmetric = SPEC[level]
    attempts = 0
    while True:
        attempts += 1
        solution = random_solution(rng)
        if level in ("easy", "medium"):
            target = rng.randint(lo, hi)
            puzzle, clues = dig(solution, rng, target, symmetric, max_tier=1)
            if not (lo <= clues <= hi):
                continue
        else:
            puzzle, clues = dig(solution, rng, 17, symmetric, max_tier=None)
        if grade(puzzle) in tiers:
            return level, "".join(map(str, puzzle)), "".join(map(str, solution)), clues


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--count", type=int, default=1000)
    ap.add_argument("--seed", type=int, default=2026)
    ap.add_argument("--levels", default="easy,medium,hard,expert")
    ap.add_argument("--out", default=os.path.join(os.path.dirname(__file__), "..",
                                                  "app", "src", "main", "assets", "puzzles"))
    args = ap.parse_args()
    os.makedirs(args.out, exist_ok=True)
    seen = set()
    with Pool() as pool:
        for li, level in enumerate(args.levels.split(",")):
            results = []
            jobs = [(level, args.seed * 1_000_003 + li * 100_000 + k) for k in range(args.count * 2)]
            for _, p, s, clues in pool.imap(make_one, jobs, chunksize=4):
                if p in seen:
                    continue
                seen.add(p)
                assert count_solutions([int(c) for c in p], 2) == 1
                results.append((p, s, clues))
                if len(results) % 100 == 0:
                    print(f"{level}: {len(results)}", file=sys.stderr, flush=True)
                if len(results) == args.count:
                    break
            pool_clues = [c for _, _, c in results]
            print(f"{level}: {len(results)} puzzles, clues {min(pool_clues)}-{max(pool_clues)}, "
                  f"avg {sum(pool_clues) / len(pool_clues):.1f}", file=sys.stderr)
            # Levels get gradually harder within a pack: most clues first.
            results.sort(key=lambda r: -r[2])
            with open(os.path.join(args.out, f"{level}.txt"), "w") as f:
                for p, s, _ in results:
                    f.write(f"{p},{s}\n")


if __name__ == "__main__":
    main()
