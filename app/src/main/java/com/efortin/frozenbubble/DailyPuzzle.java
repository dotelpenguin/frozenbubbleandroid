/*
 *                 [[ Frozen-Bubble ]]
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * version 2 or 3, as published by the Free Software Foundation.
 */

package com.efortin.frozenbubble;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The Daily Puzzle: one new level a day, the same on every phone, made
 * on the phone (no internet) from the date.
 * <p>The level is built the way <code>tools/levels/generate.py</code>
 * builds the Easy, Medium and Hard packs: a mirror-symmetric shape hung
 * from the top, filled with same-colour patches, kept only if its
 * complexity suits the day.  Monday is easy and the week gets harder up
 * to Sunday.
 * <p>The random numbers come from this class's own generator
 * (SplitMix64), not <code>java.util.Random</code>, so the same date
 * gives the same level on every phone and every version of the game.
 * <b>Changing anything in the generator changes every day's level</b>:
 * players comparing a day's puzzle would then see different ones.
 * <p>Each day keeps its best score (fewest shots), and solving days in a
 * row makes a streak.  A missed day stays missed: there is no catching
 * up, so there is nothing to nag about.
 */
public final class DailyPuzzle {

  /** Intent extra: the date (yyyymmdd) of the daily level being played. */
  public static final String EXTRA_DATE = "dailyDate";

  private static final String KEY_BEST        = "daily_best_";  // + date
  private static final String KEY_LAST_WON    = "daily_last_won";
  private static final String KEY_STREAK      = "daily_streak";
  private static final String KEY_BEST_STREAK = "daily_best_streak";
  private static final String KEY_WINS        = "daily_wins";

  private DailyPuzzle() {
  }

  /*
   * The dates.
   */

  /** Today's date, yyyymmdd, on the phone's clock. */
  public static String today() {
    return key(Calendar.getInstance());
  }

  private static String key(Calendar c) {
    return String.format(Locale.ROOT, "%04d%02d%02d", c.get(Calendar.YEAR),
                         c.get(Calendar.MONTH) + 1,
                         c.get(Calendar.DAY_OF_MONTH));
  }

  private static Calendar calendar(String date) {
    Calendar c = Calendar.getInstance();
    c.clear();
    c.set(Integer.parseInt(date.substring(0, 4)),
          Integer.parseInt(date.substring(4, 6)) - 1,
          Integer.parseInt(date.substring(6, 8)), 12, 0);
    return c;
  }

  /** The day before a date. */
  static String dayBefore(String date) {
    Calendar c = calendar(date);
    c.add(Calendar.DAY_OF_MONTH, -1);
    return key(c);
  }

  /** 0 Monday .. 6 Sunday. */
  static int weekday(String date) {
    int d = calendar(date).get(Calendar.DAY_OF_WEEK);  // 1 Sunday .. 7
    return (d + 5) % 7;
  }

  /*
   * Results.
   */

  /** A solved daily puzzle, for the popup. */
  public static final class Result {
    public final int shots;
    public final int best;      // the day's best, this one included
    public final int streak;    // days in a row, this one included
    Result(int shots, int best, int streak) {
      this.shots  = shots;
      this.best   = best;
      this.streak = streak;
    }
  }

  /** The last puzzle solved (for the popup after the win). */
  public static volatile Result lastResult = null;

  /**
   * Record a solved daily puzzle: the day's best score and the streak.
   * @param date - the puzzle's date (the day it was started).
   * @param shots - the shots it took.
   */
  public static synchronized Result recordWin(Context context, String date,
                                              int shots) {
    SharedPreferences sp = Prefs.get(context);
    SharedPreferences.Editor ed = sp.edit();
    int best = sp.getInt(KEY_BEST + date, 0);
    best = (best <= 0) ? shots : Math.min(best, shots);
    ed.putInt(KEY_BEST + date, best);
    String last   = sp.getString(KEY_LAST_WON, "");
    int    streak = sp.getInt(KEY_STREAK, 0);
    if (!date.equals(last)) {
      // The first win of this day: it carries the streak on from
      // yesterday, or starts a new one.
      streak = dayBefore(date).equals(last) ? (streak + 1) : 1;
      ed.putString(KEY_LAST_WON, date);
      ed.putInt(KEY_STREAK, streak);
      ed.putInt(KEY_WINS, sp.getInt(KEY_WINS, 0) + 1);
      ed.putInt(KEY_BEST_STREAK,
                Math.max(streak, sp.getInt(KEY_BEST_STREAK, 0)));
    }
    ed.apply();
    lastResult = new Result(shots, best, streak);
    return lastResult;
  }

  /** Whether today's puzzle has been solved. */
  public static boolean doneToday(Context context) {
    return today().equals(Prefs.get(context).getString(KEY_LAST_WON, ""));
  }

  /** Days in a row solved, up to today (0 if yesterday was missed). */
  public static int streak(Context context) {
    SharedPreferences sp = Prefs.get(context);
    String last  = sp.getString(KEY_LAST_WON, "");
    String today = today();
    boolean alive = last.equals(today) || last.equals(dayBefore(today));
    return alive ? sp.getInt(KEY_STREAK, 0) : 0;
  }

  public static int bestStreak(Context context) {
    return Prefs.get(context).getInt(KEY_BEST_STREAK, 0);
  }

  /** Daily puzzles solved, ever. */
  public static int wins(Context context) {
    return Prefs.get(context).getInt(KEY_WINS, 0);
  }

  /*
   * The level.
   */

  /** The day's level, in the level file format (one level). */
  public static byte[] levelData(String date) {
    int[][] g = generate(date);
    StringBuilder sb = new StringBuilder();
    for (int y = 0; y < ROWS; y++) {
      if ((y % 2) == 1) {
        sb.append("  ");
      }
      for (int x = (y % 2); x < COLS; x++) {
        sb.append((g[x][y] < 0) ? "-" : Integer.toString(g[x][y]));
        sb.append((x < (COLS - 1)) ? "   " : "\n");
      }
    }
    return sb.toString().getBytes();
  }

  private static final int COLS = 8;
  private static final int ROWS = 10;

  /*
   * Each weekday's settings (Monday first): colours (min, max), patch
   * sizes (min, max), complexity (min, max), the most of the level one
   * shot may clear (%), and depth in rows (min, max).  Monday and
   * Tuesday are like the Easy pack, Wednesday and Thursday like Medium,
   * the weekend like Hard.
   */
  private static final int[][] DAYS = {
    { 3, 4,  3, 7,   4, 15,  60,  3, 6 },   // Monday
    { 4, 5,  3, 6,  10, 18,  50,  4, 7 },   // Tuesday
    { 5, 6,  2, 5,  15, 24,  40,  5, 8 },   // Wednesday
    { 5, 6,  2, 4,  18, 26,  35,  5, 8 },   // Thursday
    { 6, 7,  2, 4,  22, 30,  30,  6, 8 },   // Friday
    { 7, 8,  1, 3,  26, 36,  25,  6, 9 },   // Saturday
    { 7, 8,  1, 3,  30, 40,  25,  7, 9 },   // Sunday
  };
  private static final int TRIES = 3000;

  /** The day's level: [x][y] colours, -1 empty. */
  static int[][] generate(String date) {
    int[] day = DAYS[weekday(date)];
    Rng rng = new Rng(Long.parseLong(date));
    int[][] fallback = null;
    double fallbackMiss = Double.MAX_VALUE;
    for (int t = 0; t < TRIES; t++) {
      int depth = rng.between(day[7], day[8]);
      boolean[][] cells = shape(rng, depth);
      if (count(cells) < 12) {
        continue;
      }
      int n = rng.between(day[0], day[1]);
      int[][] g = fill(rng, cells, n, day[2], day[3]);
      double[] m = measure(g);   // colours, complexity, one shot
      if (m[0] < day[0]) {
        continue;
      }
      double miss = Math.max(0, day[4] - m[1]) + Math.max(0, m[1] - day[5]) +
                    (10 * Math.max(0, m[2] - (day[6] / 100.)));
      if (miss == 0) {
        return g;
      }
      if (miss < fallbackMiss) {
        fallbackMiss = miss;
        fallback     = g;
      }
    }
    return fallback;
  }

  /** SplitMix64: a small random generator that never changes. */
  private static final class Rng {
    private long state;

    Rng(long seed) {
      // Mix the seed first: dates next to each other must not give
      // streams that are the same one, shifted.
      state = seed;
      state = next() ^ 0x2545F4914F6CDD1DL;
    }

    long next() {
      long z = (state += 0x9E3779B97F4A7C15L);
      z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
      z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
      return z ^ (z >>> 31);
    }

    /** 0 .. n - 1. */
    int below(int n) {
      return (int) ((next() >>> 1) % n);
    }

    /** lo .. hi. */
    int between(int lo, int hi) {
      return lo + below((hi - lo) + 1);
    }

    /** 0 (included) .. 1 (excluded). */
    double unit() {
      return (next() >>> 11) * 0x1.0p-53;
    }
  }

  private static boolean onGrid(int x, int y) {
    return (x >= 0) && (x < COLS) && (y >= 0) && (y < ROWS) &&
           !(((y % 2) == 1) && (x == 0));
  }

  /** The spots next to a spot (odd rows are shifted half a bubble). */
  private static List<int[]> neighbours(int x, int y) {
    List<int[]> out = new ArrayList<int[]>(6);
    int[][] cand;
    if ((y % 2) == 1) {
      cand = new int[][] { { x - 1, y }, { x + 1, y }, { x - 1, y - 1 },
                           { x, y - 1 }, { x - 1, y + 1 }, { x, y + 1 } };
    }
    else {
      cand = new int[][] { { x - 1, y }, { x + 1, y }, { x, y - 1 },
                           { x + 1, y - 1 }, { x, y + 1 }, { x + 1, y + 1 } };
    }
    for (int[] c : cand) {
      if (onGrid(c[0], c[1])) {
        out.add(c);
      }
    }
    return out;
  }

  /** The spot's mirror image (left to right). */
  private static int mirrorX(int x, int y) {
    return ((y % 2) == 0) ? (7 - x) : (8 - x);
  }

  private static int count(boolean[][] cells) {
    int n = 0;
    for (int x = 0; x < COLS; x++) {
      for (int y = 0; y < ROWS; y++) {
        if (cells[x][y]) {
          n++;
        }
      }
    }
    return n;
  }

  /** A mirror-symmetric set of spots, every one hanging from the top. */
  private static boolean[][] shape(Rng rng, int depth) {
    int kind = rng.below(8);
    boolean[][] cells = new boolean[COLS][ROWS];
    for (int y = 0; y < depth; y++) {
      double t = y / (double) Math.max(1, depth - 1);
      for (int x = (y % 2); x < COLS; x++) {
        // Distance from the centre line, 0 (middle) .. 1 (edge).
        double cx = ((y % 2) == 0) ? 3.5 : 4.0;
        double d  = Math.abs(x - cx) / 3.5;
        boolean keep;
        switch (kind) {
          case 0:  keep = true; break;                                // block
          case 1:  keep = d <= (1.05 - (0.9 * t)); break;             // V
          case 2:  keep = d <= (0.35 + (0.8 * (1 - Math.abs((2 * t) - 1))));
                   break;                                             // diamond
          case 3:  keep = (y < 2) || ((x % 3) != 1); break;           // pillars
          case 4:  keep = d <= (0.3 + (0.8 * Math.abs((2 * t) - 1)));
                   break;                                             // hourglass
          case 5:  keep = rng.unit() < (0.85 - (0.3 * d)); break;     // blob
          case 6:  keep = (y < 2) || (d > 0.45); break;               // arch
          default: keep = !((y > 1) && (((x + y) % 4) == 0)); break;  // holes
        }
        if (keep) {
          cells[x][y] = true;
          cells[mirrorX(x, y)][y] = true;
        }
      }
    }
    // Keep only what hangs from the top row.
    boolean[][] kept = new boolean[COLS][ROWS];
    List<int[]> stack = new ArrayList<int[]>();
    for (int x = 0; x < COLS; x++) {
      if (cells[x][0]) {
        kept[x][0] = true;
        stack.add(new int[] { x, 0 });
      }
    }
    while (!stack.isEmpty()) {
      int[] p = stack.remove(stack.size() - 1);
      for (int[] q : neighbours(p[0], p[1])) {
        if (cells[q[0]][q[1]] && !kept[q[0]][q[1]]) {
          kept[q[0]][q[1]] = true;
          stack.add(q);
        }
      }
    }
    return kept;
  }

  /** Colour the spots with same-colour patches, mirrored. */
  private static int[][] fill(Rng rng, boolean[][] cells, int colours,
                              int patchMin, int patchMax) {
    // The palette: colours of the 8, in a random order.
    int[] all = { 0, 1, 2, 3, 4, 5, 6, 7 };
    for (int i = 0; i < colours; i++) {
      int j = i + rng.below(8 - i);
      int t = all[i]; all[i] = all[j]; all[j] = t;
    }
    int[][] g = new int[COLS][ROWS];
    for (int[] col : g) {
      java.util.Arrays.fill(col, -1);
    }
    for (int y = 0; y < ROWS; y++) {
      for (int x = (y % 2); x < COLS; x++) {
        if (!cells[x][y] || (g[x][y] >= 0)) {
          continue;
        }
        int c    = all[rng.below(colours)];
        int size = rng.between(patchMin, patchMax);
        List<int[]> group    = new ArrayList<int[]>();
        List<int[]> frontier = new ArrayList<int[]>();
        Set<Integer> inGroup = new HashSet<Integer>();
        group.add(new int[] { x, y });
        frontier.add(new int[] { x, y });
        inGroup.add((y * COLS) + x);
        while (!frontier.isEmpty() && (group.size() < size)) {
          int[] p = frontier.remove(rng.below(frontier.size()));
          for (int[] q : neighbours(p[0], p[1])) {
            if (cells[q[0]][q[1]] && (g[q[0]][q[1]] < 0) &&
                !inGroup.contains((q[1] * COLS) + q[0])) {
              group.add(q);
              frontier.add(q);
              inGroup.add((q[1] * COLS) + q[0]);
              if (group.size() >= size) {
                break;
              }
            }
          }
        }
        for (int[] p : group) {
          g[p[0]][p[1]] = c;
          int mx = mirrorX(p[0], p[1]);
          if (g[mx][p[1]] < 0) {
            g[mx][p[1]] = c;
          }
        }
      }
    }
    return g;
  }

  /** How many bubbles still hang from the top without the removed ones. */
  private static int attachedCount(int[][] g, boolean[][] removed) {
    boolean[][] seen = new boolean[COLS][ROWS];
    List<int[]> stack = new ArrayList<int[]>();
    int n = 0;
    for (int x = 0; x < COLS; x++) {
      if ((g[x][0] >= 0) && !removed[x][0]) {
        seen[x][0] = true;
        stack.add(new int[] { x, 0 });
        n++;
      }
    }
    while (!stack.isEmpty()) {
      int[] p = stack.remove(stack.size() - 1);
      for (int[] q : neighbours(p[0], p[1])) {
        if ((g[q[0]][q[1]] >= 0) && !removed[q[0]][q[1]] &&
            !seen[q[0]][q[1]]) {
          seen[q[0]][q[1]] = true;
          stack.add(q);
          n++;
        }
      }
    }
    return n;
  }

  /**
   * The level's colours, complexity and "one shot" (the most of it one
   * shot can clear), as fblevels.measure() works them out.
   */
  private static double[] measure(int[][] g) {
    int total = 0;
    boolean[] used = new boolean[8];
    for (int x = 0; x < COLS; x++) {
      for (int y = 0; y < ROWS; y++) {
        if (g[x][y] >= 0) {
          total++;
          used[g[x][y]] = true;
        }
      }
    }
    int colours = 0;
    for (boolean u : used) {
      if (u) {
        colours++;
      }
    }
    boolean[][] seen = new boolean[COLS][ROWS];
    int singles = 0, bestDrop = 0;
    double oneShot = 0;
    for (int x = 0; x < COLS; x++) {
      for (int y = 0; y < ROWS; y++) {
        if ((g[x][y] < 0) || seen[x][y]) {
          continue;
        }
        // A cluster of one colour.
        boolean[][] comp = new boolean[COLS][ROWS];
        List<int[]> stack = new ArrayList<int[]>();
        stack.add(new int[] { x, y });
        seen[x][y] = true;
        comp[x][y] = true;
        int size = 0;
        while (!stack.isEmpty()) {
          int[] p = stack.remove(stack.size() - 1);
          size++;
          for (int[] q : neighbours(p[0], p[1])) {
            if (!seen[q[0]][q[1]] && (g[q[0]][q[1]] == g[x][y])) {
              seen[q[0]][q[1]] = true;
              comp[q[0]][q[1]] = true;
              stack.add(q);
            }
          }
        }
        if (size == 1) {
          singles++;
        }
        else {
          int drop = (total - size) - attachedCount(g, comp);
          bestDrop = Math.max(bestDrop, drop);
          oneShot  = Math.max(oneShot, (size + drop) / (double) total);
        }
      }
    }
    double complexity = (2 * colours) + (0.6 * singles) + (0.2 * total) -
                        (0.25 * bestDrop);
    return new double[] { colours, complexity, oneShot };
  }
}
