import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Generates the puzzle packs of the Sudoku variants:
 *
 *   app/src/main/assets/puzzles/{jigsaw,killer,diagonal,mini}/{easy,medium,hard,expert}.txt
 *
 * Every puzzle has exactly one solution. Line formats (digits 1-9 then A=10, B=11, C=12; 0 = empty):
 *   diagonal  puzzle,solution
 *   mini      puzzle,solution                  (6x6, boxes of 2 rows x 3 columns)
 *   jigsaw    puzzle,solution,regions          (12x12, regions as letters a-l)
 *   killer    puzzle,solution,cages,sums       (cage id per cell in base 62, sums separated by '.')
 *
 * Difficulty:
 *   diagonal / jigsaw: graded by the human techniques needed (like the classic packs):
 *     easy and medium need singles only (medium has fewer clues), hard needs locked candidates
 *     or subsets, expert needs fish or more.
 *   killer: graded by structure: easy has small cages and many givens, expert has bigger cages
 *     and no givens at all.
 *   mini: almost every 6x6 puzzle falls to singles, so easy, medium and hard are singles-only
 *     with 18-20, 14-16 and as few clues as possible (about 10-12); expert needs more than singles.
 *
 * Usage (JDK 17+):  java tools/VariantGenerator.java [count] [variants] [seed]
 * e.g. java tools/VariantGenerator.java 1000 mini
 * The output is deterministic for a given count and seed; each variant has a fixed seed index
 * (VARIANTS), so generating one variant alone gives the same pack as generating all of them.
 */
public class VariantGenerator {
    static final String DIGITS = "0123456789ABC";
    static final String BASE62 = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    static final String[] LEVELS = {"easy", "medium", "hard", "expert"};
    /** Seed index of each variant: its position here plus one. Append new variants at the end. */
    static final List<String> VARIANTS = List.of("diagonal", "jigsaw", "killer", "mini");

    // ------------------------------------------------------------------ shape ----

    /** Grid geometry: size, regions, optional diagonals and optional killer cages. */
    static final class Shape {
        final int n, cells, full;
        final int[] region;
        final boolean diagonals;
        final int[][] units;
        final int[][] unitsOf;
        int[] cageOf;
        int[] cageSum;
        int[][] cages;

        Shape(int n, int[] region, boolean diagonals) {
            this.n = n;
            this.cells = n * n;
            this.full = (1 << n) - 1;
            this.region = region;
            this.diagonals = diagonals;
            List<int[]> u = new ArrayList<>();
            for (int r = 0; r < n; r++) {
                int[] a = new int[n];
                for (int c = 0; c < n; c++) a[c] = r * n + c;
                u.add(a);
            }
            for (int c = 0; c < n; c++) {
                int[] a = new int[n];
                for (int r = 0; r < n; r++) a[r] = r * n + c;
                u.add(a);
            }
            for (int g = 0; g < n; g++) {
                int[] a = new int[n];
                int k = 0;
                for (int i = 0; i < cells; i++) if (region[i] == g) a[k++] = i;
                if (k != n) throw new IllegalStateException("region size");
                u.add(a);
            }
            if (diagonals) {
                int[] a = new int[n], b = new int[n];
                for (int k = 0; k < n; k++) {
                    a[k] = k * n + k;
                    b[k] = k * n + (n - 1 - k);
                }
                u.add(a);
                u.add(b);
            }
            units = u.toArray(new int[0][]);
            List<List<Integer>> of = new ArrayList<>();
            for (int i = 0; i < cells; i++) of.add(new ArrayList<>());
            for (int k = 0; k < units.length; k++) for (int i : units[k]) of.get(i).add(k);
            unitsOf = new int[cells][];
            for (int i = 0; i < cells; i++) unitsOf[i] = of.get(i).stream().mapToInt(Integer::intValue).toArray();
        }

        void setCages(int[] cageOf, int[] solution) {
            this.cageOf = cageOf;
            int count = Arrays.stream(cageOf).max().orElse(-1) + 1;
            cageSum = new int[count];
            List<List<Integer>> members = new ArrayList<>();
            for (int k = 0; k < count; k++) members.add(new ArrayList<>());
            for (int i = 0; i < cells; i++) {
                cageSum[cageOf[i]] += solution[i];
                members.get(cageOf[i]).add(i);
            }
            cages = new int[count][];
            for (int k = 0; k < count; k++) cages[k] = members.get(k).stream().mapToInt(Integer::intValue).toArray();
        }

        static int[] boxes(int n, int boxRows, int boxCols) {
            int[] r = new int[n * n];
            for (int i = 0; i < n * n; i++) {
                int row = i / n, col = i % n;
                r[i] = (row / boxRows) * (n / boxCols) + col / boxCols;
            }
            return r;
        }
    }

    // ----------------------------------------------------------------- solver ----

    /** COMBO[used][count][sum]: digits (bitmask over 1..9) usable to fill `count` cells summing to `sum`. */
    static final int[][][] COMBO = new int[512][10][46];

    static {
        for (int m = 0; m < 512; m++) {
            int sum = 0;
            for (int d = 0; d < 9; d++) if ((m >> d & 1) == 1) sum += d + 1;
            int k = Integer.bitCount(m);
            for (int u = 0; u < 512; u++) if ((m & u) == 0) COMBO[u][k][sum] |= m;
        }
    }

    /** Backtracking solver with bitmasks and minimum-remaining-values ordering. */
    static final class Solver {
        final Shape s;
        final int[] grid, used, empties;
        int[] cageRem, cageLeft, cageUsed;
        long nodes, nodeLimit;
        int found, limit, nEmpty;
        int[] first, second;
        SplittableRandom rng;

        Solver(Shape s) {
            this.s = s;
            grid = new int[s.cells];
            used = new int[s.units.length];
            empties = new int[s.cells];
        }

        /** Number of solutions up to [limit], or -1 when the node budget ran out. */
        int count(int[] puzzle, int limit, long nodeLimit, SplittableRandom rng) {
            this.limit = limit;
            this.nodeLimit = nodeLimit;
            this.rng = rng;
            nodes = 0;
            found = 0;
            first = null;
            second = null;
            Arrays.fill(used, 0);
            if (s.cages != null) {
                cageRem = s.cageSum.clone();
                cageLeft = new int[s.cages.length];
                cageUsed = new int[s.cages.length];
                for (int k = 0; k < s.cages.length; k++) cageLeft[k] = s.cages[k].length;
            }
            nEmpty = 0;
            for (int i = 0; i < s.cells; i++) {
                int v = puzzle[i];
                grid[i] = v;
                if (v == 0) {
                    empties[nEmpty++] = i;
                    continue;
                }
                int b = 1 << (v - 1);
                for (int u : s.unitsOf[i]) {
                    if ((used[u] & b) != 0) return 0;
                    used[u] |= b;
                }
                if (s.cages != null) {
                    int c = s.cageOf[i];
                    if ((cageUsed[c] & b) != 0) return 0;
                    cageUsed[c] |= b;
                    cageRem[c] -= v;
                    cageLeft[c]--;
                    if (cageRem[c] < 0) return 0;
                }
            }
            if (s.cages != null) {
                for (int k = 0; k < s.cages.length; k++) {
                    if (cageLeft[k] == 0 && cageRem[k] != 0) return 0;
                    if (cageLeft[k] > 0 && (cageRem[k] > 45 || COMBO[cageUsed[k]][cageLeft[k]][cageRem[k]] == 0)) return 0;
                }
            }
            boolean aborted = !rec(0);
            return aborted ? -1 : found;
        }

        private int candidates(int i) {
            int m = 0;
            for (int u : s.unitsOf[i]) m |= used[u];
            m = s.full & ~m;
            if (s.cages != null) {
                int c = s.cageOf[i];
                int r = cageRem[c];
                m &= r > 45 ? 0 : COMBO[cageUsed[c]][cageLeft[c]][r];
            }
            return m;
        }

        /** Returns false when aborted by the node limit. */
        private boolean rec(int k) {
            if (++nodes > nodeLimit) return false;
            if (k == nEmpty) {
                found++;
                if (first == null) first = grid.clone();
                else if (second == null) second = grid.clone();
                return true;
            }
            int best = -1, bestMask = 0, bestCount = 99;
            for (int j = k; j < nEmpty; j++) {
                int m = candidates(empties[j]);
                int c = Integer.bitCount(m);
                if (c < bestCount) {
                    best = j;
                    bestMask = m;
                    bestCount = c;
                    if (c <= 1) break;
                }
            }
            if (bestCount == 0) return true;
            int tmp = empties[k];
            empties[k] = empties[best];
            empties[best] = tmp;
            int i = empties[k];
            int[] digits = new int[bestCount];
            for (int d = 0, t = 0; d < s.n; d++) if ((bestMask >> d & 1) == 1) digits[t++] = d;
            if (rng != null) {
                for (int a = digits.length - 1; a > 0; a--) {
                    int b = rng.nextInt(a + 1);
                    int x = digits[a];
                    digits[a] = digits[b];
                    digits[b] = x;
                }
            }
            for (int d : digits) {
                int b = 1 << d;
                for (int u : s.unitsOf[i]) used[u] |= b;
                int c = -1;
                if (s.cages != null) {
                    c = s.cageOf[i];
                    cageUsed[c] |= b;
                    cageRem[c] -= d + 1;
                    cageLeft[c]--;
                }
                grid[i] = d + 1;
                boolean ok = rec(k + 1);
                for (int u : s.unitsOf[i]) used[u] &= ~b;
                if (c >= 0) {
                    cageUsed[c] &= ~b;
                    cageRem[c] += d + 1;
                    cageLeft[c]++;
                }
                grid[i] = 0;
                if (!ok) return false;
                if (found >= limit) return true;
            }
            empties[best] = empties[k];
            empties[k] = tmp;
            return true;
        }
    }

    // ----------------------------------------------------------------- grader ----

    /** Human-style logic solver. Returns 1 singles, 2 locked candidates/subsets, 3 fish, 4 unsolved. */
    static int grade(Shape s, int[] puzzle) {
        int[] g = puzzle.clone();
        int[] cand = new int[s.cells];
        for (int i = 0; i < s.cells; i++) {
            if (g[i] != 0) continue;
            int m = 0;
            for (int u : s.unitsOf[i]) for (int p : s.units[u]) if (g[p] != 0) m |= 1 << (g[p] - 1);
            cand[i] = s.full & ~m;
        }
        int tier = 1;
        while (true) {
            boolean done = true;
            for (int v : g) if (v == 0) { done = false; break; }
            if (done) return tier;
            if (singles(s, g, cand)) continue;
            if (locked(s, g, cand) || subsets(s, g, cand)) { tier = Math.max(tier, 2); continue; }
            if (fish(s, g, cand)) { tier = Math.max(tier, 3); continue; }
            return 4;
        }
    }

    static void place(Shape s, int[] g, int[] cand, int i, int d) {
        g[i] = d + 1;
        cand[i] = 0;
        for (int u : s.unitsOf[i]) for (int p : s.units[u]) cand[p] &= ~(1 << d);
    }

    static boolean singles(Shape s, int[] g, int[] cand) {
        boolean progress = false;
        for (int i = 0; i < s.cells; i++) {
            if (g[i] == 0 && Integer.bitCount(cand[i]) == 1) {
                place(s, g, cand, i, Integer.numberOfTrailingZeros(cand[i]));
                progress = true;
            }
        }
        for (int[] unit : s.units) {
            for (int d = 0; d < s.n; d++) {
                int b = 1 << d, spot = -1, count = 0;
                for (int i : unit) if ((cand[i] & b) != 0) { spot = i; count++; }
                if (count == 1 && g[spot] == 0) {
                    place(s, g, cand, spot, d);
                    progress = true;
                }
            }
        }
        return progress;
    }

    static boolean locked(Shape s, int[] g, int[] cand) {
        boolean progress = false;
        for (int a = 0; a < s.units.length; a++) {
            for (int d = 0; d < s.n; d++) {
                int b = 1 << d;
                List<Integer> spots = new ArrayList<>();
                for (int i : s.units[a]) if ((cand[i] & b) != 0) spots.add(i);
                if (spots.size() < 2) continue;
                // every other unit that contains all the spots
                for (int u : s.unitsOf[spots.get(0)]) {
                    if (u == a) continue;
                    boolean all = true;
                    for (int i : spots) {
                        boolean in = false;
                        for (int x : s.unitsOf[i]) if (x == u) { in = true; break; }
                        if (!in) { all = false; break; }
                    }
                    if (!all) continue;
                    for (int j : s.units[u]) {
                        if (!spots.contains(j) && (cand[j] & b) != 0) {
                            boolean inA = false;
                            for (int x : s.unitsOf[j]) if (x == a) { inA = true; break; }
                            if (!inA) {
                                cand[j] &= ~b;
                                progress = true;
                            }
                        }
                    }
                }
            }
        }
        return progress;
    }

    static boolean subsets(Shape s, int[] g, int[] cand) {
        boolean progress = false;
        for (int[] unit : s.units) {
            int[] empty = Arrays.stream(unit).filter(i -> g[i] == 0).toArray();
            for (int size = 2; size <= 3; size++) {
                if (empty.length <= size) continue;
                // naked
                for (int[] combo : combos(empty.length, size)) {
                    int m = 0;
                    for (int k : combo) m |= cand[empty[k]];
                    if (Integer.bitCount(m) != size) continue;
                    for (int k = 0; k < empty.length; k++) {
                        boolean inside = false;
                        for (int x : combo) if (x == k) { inside = true; break; }
                        if (!inside && (cand[empty[k]] & m) != 0) {
                            cand[empty[k]] &= ~m;
                            progress = true;
                        }
                    }
                }
                // hidden
                int present = 0;
                for (int i : empty) present |= cand[i];
                int[] digits = new int[Integer.bitCount(present)];
                for (int d = 0, t = 0; d < s.n; d++) if ((present >> d & 1) == 1) digits[t++] = d;
                for (int[] combo : combos(digits.length, size)) {
                    int m = 0;
                    for (int k : combo) m |= 1 << digits[k];
                    int count = 0;
                    for (int i : empty) if ((cand[i] & m) != 0) count++;
                    if (count != size) continue;
                    for (int i : empty) {
                        if ((cand[i] & m) != 0 && (cand[i] & ~m) != 0) {
                            cand[i] &= m;
                            progress = true;
                        }
                    }
                }
            }
        }
        return progress;
    }

    static boolean fish(Shape s, int[] g, int[] cand) {
        boolean progress = false;
        int n = s.n;
        for (int size = 2; size <= 3; size++) {
            for (int d = 0; d < n; d++) {
                int b = 1 << d;
                for (int base = 0; base < 2; base++) {
                    List<int[]> lines = new ArrayList<>();
                    for (int li = 0; li < n; li++) {
                        int pos = 0;
                        for (int k = 0; k < n; k++) {
                            int i = base == 0 ? li * n + k : k * n + li;
                            if ((cand[i] & b) != 0) pos |= 1 << k;
                        }
                        int c = Integer.bitCount(pos);
                        if (c >= 2 && c <= size) lines.add(new int[]{li, pos});
                    }
                    for (int[] combo : combos(lines.size(), size)) {
                        int cover = 0;
                        int baseLines = 0;
                        for (int k : combo) {
                            cover |= lines.get(k)[1];
                            baseLines |= 1 << lines.get(k)[0];
                        }
                        if (Integer.bitCount(cover) != size) continue;
                        for (int k = 0; k < n; k++) {
                            if ((cover >> k & 1) == 0) continue;
                            for (int li = 0; li < n; li++) {
                                if ((baseLines >> li & 1) == 1) continue;
                                int i = base == 0 ? li * n + k : k * n + li;
                                if ((cand[i] & b) != 0) {
                                    cand[i] &= ~b;
                                    progress = true;
                                }
                            }
                        }
                    }
                }
            }
        }
        return progress;
    }

    static List<int[]> combos(int n, int k) {
        List<int[]> out = new ArrayList<>();
        int[] c = new int[k];
        for (int i = 0; i < k; i++) c[i] = i;
        if (k > n) return out;
        while (true) {
            out.add(c.clone());
            int i = k - 1;
            while (i >= 0 && c[i] == n - k + i) i--;
            if (i < 0) return out;
            c[i]++;
            for (int j = i + 1; j < k; j++) c[j] = c[j - 1] + 1;
        }
    }

    // -------------------------------------------------------------- generation ----

    static final long UNIQUE_BUDGET = 200_000;

    static boolean unique(Solver solver, int[] puzzle) {
        return solver.count(puzzle, 2, UNIQUE_BUDGET, null) == 1;
    }

    /** Removes clues (in 180-degree symmetric pairs) while the solution stays unique and gradeable. */
    static int[] dig(Shape s, int[] solution, SplittableRandom rng, int minClues, int maxTier) {
        Solver solver = new Solver(s);
        int[] p = solution.clone();
        int[] order = shuffled(s.cells, rng);
        int clues = s.cells;
        for (int i : order) {
            if (clues <= minClues) break;
            if (p[i] == 0) continue;
            int j = s.cells - 1 - i;
            boolean pair = j != i && p[j] != 0 && clues - 2 >= minClues;
            int vi = p[i], vj = p[j];
            p[i] = 0;
            if (pair) p[j] = 0;
            boolean ok = unique(solver, p) && (maxTier == 0 || grade(s, p) <= maxTier);
            if (ok) {
                clues -= pair ? 2 : 1;
            } else {
                p[i] = vi;
                if (pair) p[j] = vj;
            }
        }
        return p;
    }

    static int[] shuffled(int n, SplittableRandom rng) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = i;
        for (int i = n - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
        return a;
    }

    static int[] randomSolution(Shape s, SplittableRandom rng, long budget) {
        Solver solver = new Solver(s);
        int r = solver.count(new int[s.cells], 1, budget, rng);
        return r == 1 ? solver.first : null;
    }

    static int clueCount(int[] p) {
        int c = 0;
        for (int v : p) if (v != 0) c++;
        return c;
    }

    /** One generated puzzle with its sort key (lower = easier). */
    record Result(String line, String key, double sortKey) {}

    // ---- diagonal ----

    static Result diagonal(String level, SplittableRandom rng) {
        Shape s = new Shape(9, Shape.boxes(9, 3, 3), true);
        while (true) {
            int[] sol = randomSolution(s, rng, 1_000_000);
            if (sol == null) continue;
            int[] p;
            int tier;
            switch (level) {
                case "easy" -> {
                    int target = 36 + rng.nextInt(5);
                    p = dig(s, sol, rng, target, 1);
                    if (clueCount(p) > 40) continue;
                }
                case "medium" -> {
                    int target = 27 + rng.nextInt(5);
                    p = dig(s, sol, rng, target, 1);
                    if (clueCount(p) > 31) continue;
                }
                default -> p = dig(s, sol, rng, 0, 0);
            }
            tier = grade(s, p);
            boolean ok = switch (level) {
                case "easy", "medium" -> tier == 1;
                case "hard" -> tier == 2;
                default -> tier >= 3;
            };
            if (!ok) continue;
            String ps = encode(p), ss = encode(sol);
            return new Result(ps + "," + ss, ps, -clueCount(p));
        }
    }

    // ---- mini 6x6 ----

    static Result mini(String level, SplittableRandom rng) {
        Shape s = new Shape(6, Shape.boxes(6, 2, 3), false);
        while (true) {
            int[] sol = randomSolution(s, rng, 100_000);
            if (sol == null) continue;
            int[] p;
            switch (level) {
                case "easy" -> {
                    p = dig(s, sol, rng, 18 + rng.nextInt(3), 1);
                    if (clueCount(p) > 20) continue;
                }
                case "medium" -> {
                    p = dig(s, sol, rng, 14 + rng.nextInt(3), 1);
                    if (clueCount(p) > 16) continue;
                }
                case "hard" -> p = dig(s, sol, rng, 0, 1);
                default -> {
                    p = dig(s, sol, rng, 0, 0);
                    if (grade(s, p) < 2) continue;
                }
            }
            String ps = encode(p), ss = encode(sol);
            return new Result(ps + "," + ss, ps, -clueCount(p));
        }
    }

    // ---- jigsaw 12x12 ----

    /**
     * Irregular 12x12 regions: starts from 3x4 boxes and repeatedly moves a border cell of
     * region A into a neighbouring region B while a cell of B that touches A moves into A
     * (sizes stay 12), keeping both regions connected.
     */
    static int[] jigsawRegions(SplittableRandom rng) {
        int n = 12, cells = n * n;
        int[] region = Shape.boxes(n, 3, 4);
        int moves = 0;
        for (int attempt = 0; attempt < 50_000 && moves < 400; attempt++) {
            int a = rng.nextInt(cells);
            int[] nb = neighbours(a, n);
            int x = nb[rng.nextInt(nb.length)];
            int ra = region[a], rb = region[x];
            if (ra == rb) continue;
            // cells of B (other than x's swap partner a) that touch A
            List<Integer> options = new ArrayList<>();
            for (int i = 0; i < cells; i++) {
                if (region[i] != rb) continue;
                for (int j : neighbours(i, n)) {
                    if (region[j] == ra && j != a) { options.add(i); break; }
                }
            }
            if (options.isEmpty()) continue;
            int b = options.get(rng.nextInt(options.size()));
            region[a] = rb;
            region[b] = ra;
            if (connected(region, ra, n) && connected(region, rb, n)) {
                moves++;
            } else {
                region[a] = ra;
                region[b] = rb;
            }
        }
        return region;
    }

    static int[] neighbours(int i, int n) {
        int r = i / n, c = i % n;
        int[] out = new int[4];
        int k = 0;
        if (r > 0) out[k++] = i - n;
        if (r < n - 1) out[k++] = i + n;
        if (c > 0) out[k++] = i - 1;
        if (c < n - 1) out[k++] = i + 1;
        return Arrays.copyOf(out, k);
    }

    static boolean connected(int[] region, int g, int n) {
        int start = -1, total = 0;
        for (int i = 0; i < region.length; i++) if (region[i] == g) { total++; if (start < 0) start = i; }
        boolean[] seen = new boolean[region.length];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        q.add(start);
        seen[start] = true;
        int count = 0;
        while (!q.isEmpty()) {
            int i = q.poll();
            count++;
            for (int j : neighbours(i, n)) {
                if (!seen[j] && region[j] == g) {
                    seen[j] = true;
                    q.add(j);
                }
            }
        }
        return count == total;
    }

    static Result jigsaw(String level, SplittableRandom rng) {
        while (true) {
            int[] region = jigsawRegions(rng);
            Shape s = new Shape(12, region, false);
            int[] sol = randomSolution(s, rng, 300_000);
            if (sol == null) continue;
            int[] p;
            switch (level) {
                case "easy" -> {
                    p = dig(s, sol, rng, 78 + rng.nextInt(7), 1);
                    if (clueCount(p) > 84) continue;
                }
                case "medium" -> {
                    p = dig(s, sol, rng, 64 + rng.nextInt(7), 1);
                    if (clueCount(p) > 70) continue;
                }
                default -> p = dig(s, sol, rng, 0, 0);
            }
            int tier = grade(s, p);
            boolean ok = switch (level) {
                case "easy", "medium" -> tier == 1;
                case "hard" -> tier == 2;
                default -> tier >= 3;
            };
            if (!ok) continue;
            StringBuilder rs = new StringBuilder();
            for (int g : region) rs.append((char) ('a' + g));
            String ps = encode(p);
            return new Result(ps + "," + encode(sol) + "," + rs, ps + rs, -clueCount(p));
        }
    }

    // ---- killer ----

    /** Random cages of 1..maxSize cells; digits inside a cage are distinct in the solution. */
    static int[] cages(int[] sol, int maxSize, SplittableRandom rng) {
        int n = 9, cells = 81;
        int[] cageOf = new int[cells];
        Arrays.fill(cageOf, -1);
        int next = 0;
        for (int start : shuffled(cells, rng)) {
            if (cageOf[start] >= 0) continue;
            int target = 2 + rng.nextInt(maxSize - 1);
            List<Integer> cage = new ArrayList<>();
            cage.add(start);
            cageOf[start] = next;
            int digits = 1 << sol[start];
            while (cage.size() < target) {
                List<Integer> options = new ArrayList<>();
                for (int c : cage) {
                    for (int j : neighbours(c, n)) {
                        if (cageOf[j] < 0 && (digits >> sol[j] & 1) == 0 && !options.contains(j)) options.add(j);
                    }
                }
                if (options.isEmpty()) break;
                int j = options.get(rng.nextInt(options.size()));
                cage.add(j);
                cageOf[j] = next;
                digits |= 1 << sol[j];
            }
            next++;
        }
        // merge single cells into a neighbouring cage when that keeps digits distinct
        int[] size = new int[next];
        for (int c : cageOf) size[c]++;
        for (int i = 0; i < cells; i++) {
            if (size[cageOf[i]] != 1) continue;
            for (int j : neighbours(i, n)) {
                int c = cageOf[j];
                if (size[c] >= maxSize + 1) continue;
                boolean clash = false;
                for (int k = 0; k < cells; k++) if (cageOf[k] == c && sol[k] == sol[i]) { clash = true; break; }
                if (clash) continue;
                size[cageOf[i]]--;
                cageOf[i] = c;
                size[c]++;
                break;
            }
        }
        // renumber densely in reading order
        int[] map = new int[next];
        Arrays.fill(map, -1);
        int id = 0;
        for (int i = 0; i < cells; i++) {
            if (map[cageOf[i]] < 0) map[cageOf[i]] = id++;
            cageOf[i] = map[cageOf[i]];
        }
        return cageOf;
    }

    static Result killer(String level, SplittableRandom rng) {
        int maxSize, startGivens, maxGivens;
        switch (level) {
            case "easy" -> { maxSize = 3; startGivens = 16; maxGivens = 24; }
            case "medium" -> { maxSize = 4; startGivens = 6; maxGivens = 12; }
            case "hard" -> { maxSize = 5; startGivens = 0; maxGivens = 4; }
            default -> { maxSize = 4; startGivens = 0; maxGivens = 0; }
        }
        Shape classic = new Shape(9, Shape.boxes(9, 3, 3), false);
        while (true) {
            int[] sol = randomSolution(classic, rng, 1_000_000);
            if (sol == null) continue;
            Shape s = new Shape(9, Shape.boxes(9, 3, 3), false);
            int[] cageOf = cages(sol, maxSize, rng);
            s.setCages(cageOf, sol);
            int[] p = new int[81];
            for (int i : Arrays.copyOf(shuffled(81, rng), startGivens)) p[i] = sol[i];
            Solver solver = new Solver(s);
            boolean ok = false;
            while (true) {
                int r = solver.count(p, 2, 2_000_000, null);
                if (r == 1) { ok = true; break; }
                if (r != 2 || clueCount(p) >= maxGivens) break;
                List<Integer> diff = new ArrayList<>();
                for (int i = 0; i < 81; i++) if (solver.first[i] != solver.second[i]) diff.add(i);
                int i = diff.get(rng.nextInt(diff.size()));
                p[i] = sol[i];
            }
            if (!ok) continue;
            StringBuilder cs = new StringBuilder();
            for (int c : cageOf) cs.append(BASE62.charAt(c));
            StringBuilder sums = new StringBuilder();
            for (int k = 0; k < s.cageSum.length; k++) {
                if (k > 0) sums.append('.');
                sums.append(s.cageSum[k]);
            }
            String ps = encode(p);
            double avgCage = 81.0 / s.cageSum.length;
            return new Result(ps + "," + encode(sol) + "," + cs + "," + sums, ps + cs,
                -clueCount(p) * 10 + avgCage);
        }
    }

    static String encode(int[] g) {
        StringBuilder b = new StringBuilder(g.length);
        for (int v : g) b.append(DIGITS.charAt(v));
        return b.toString();
    }

    // ------------------------------------------------------------------- main ----

    interface Maker { Result make(String level, SplittableRandom rng); }

    public static void main(String[] args) throws Exception {
        int count = args.length > 0 ? Integer.parseInt(args[0]) : 1000;
        String variants = args.length > 1 ? args[1] : "diagonal,jigsaw,killer";
        long seed = args.length > 2 ? Long.parseLong(args[2]) : 2026;
        Path out = Path.of(args.length > 3 ? args[3] : "app/src/main/assets/puzzles");
        int threads = Runtime.getRuntime().availableProcessors();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            for (String variant : variants.split(",")) {
                int vi = VARIANTS.indexOf(variant) + 1;
                Maker maker = switch (variant) {
                    case "diagonal" -> VariantGenerator::diagonal;
                    case "jigsaw" -> VariantGenerator::jigsaw;
                    case "killer" -> VariantGenerator::killer;
                    case "mini" -> VariantGenerator::mini;
                    default -> throw new IllegalArgumentException(variant);
                };
                Files.createDirectories(out.resolve(variant));
                Set<String> seen = new HashSet<>();
                for (int li = 0; li < LEVELS.length; li++) {
                    String level = LEVELS[li];
                    long start = System.currentTimeMillis();
                    List<Future<Result>> jobs = new ArrayList<>();
                    int jobsCount = count + count / 5 + 10;
                    for (int k = 0; k < jobsCount; k++) {
                        long s = seed * 1_000_003L + vi * 10_000_000L + li * 1_000_000L + k;
                        jobs.add(pool.submit(() -> maker.make(level, new SplittableRandom(s))));
                    }
                    List<Result> results = new ArrayList<>();
                    for (Future<Result> f : jobs) {
                        if (results.size() == count) {
                            f.cancel(true);
                            continue;
                        }
                        Result r = f.get();
                        if (seen.add(r.key())) results.add(r);
                    }
                    if (results.size() < count) throw new IllegalStateException("not enough unique puzzles");
                    results.sort(Comparator.comparingDouble(Result::sortKey));
                    try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(out.resolve(variant).resolve(level + ".txt")))) {
                        for (Result r : results) w.print(r.line() + "\n");
                    }
                    System.err.printf("%s/%s: %d puzzles in %.1fs%n", variant, level, results.size(),
                        (System.currentTimeMillis() - start) / 1000.0);
                }
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
