/*
 *                 [[ Frozen-Bubble ]]
 *
 * Copyright (c) 2000-2003 Guillaume Cottenceau.
 * Java sourcecode - Copyright (c) 2003 Glenn Sanson.
 * Additional source - Copyright (c) 2013 Eric Fortin.
 *
 * This code is distributed under the GNU General Public License
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * version 2 or 3, as published by the Free Software Foundation.
 */

package com.efortin.frozenbubble;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.jfedor.frozenbubble.FrozenBubble;
import org.jfedor.frozenbubble.LevelManager;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The player's own level packs (My Levels), made in the level editor
 * or imported.  Each is one file, <code>packs/my&lt;N&gt;.txt</code> in
 * the app's storage, in the same text format as the built-in packs:
 * a "# name:" line, then the levels, each with its "# level:" rules.
 * Their ids ("my1", "my2"...) key their progress and best scores as for
 * any pack (LevelPacks).
 */
public final class UserPacks {
  private UserPacks() {}

  /** The editor's rows (as in every built-in pack). */
  public static final int ROWS = 10;
  /** The most levels in one pack. */
  public static final int MAX_LEVELS = 200;
  /** Largest pack file read (import). */
  private static final int MAX_BYTES = 256 * 1024;

  /** One level: its bubbles ([column][row], -1 empty) and rules. */
  public static final class Level {
    public final byte[][] cells =
        new byte[LevelManager.NUM_COLS][LevelManager.NUM_ROWS - 1];
    public LevelManager.Rules rules = new LevelManager.Rules();

    public Level() {
      for (byte[] column : cells) {
        java.util.Arrays.fill(column, (byte) -1);
      }
    }

    public Level copy() {
      Level l = new Level();
      for (int i = 0; i < cells.length; i++) {
        l.cells[i] = cells[i].clone();
      }
      l.rules = rules.copy();
      return l;
    }

    /** Whether column <code>i</code> exists in row <code>j</code>. */
    public static boolean exists(int i, int j) {
      return (i >= (j % 2)) && (i < LevelManager.NUM_COLS);
    }

    public int count() {
      int n = 0;
      for (byte[] column : cells) {
        for (byte b : column) {
          if (b >= 0) n++;
        }
      }
      return n;
    }

    /** The colours used, as a bit set (bit c for colour c). */
    public int colours() {
      int bits = 0;
      for (byte[] column : cells) {
        for (byte b : column) {
          if (b >= 0) bits |= 1 << b;
        }
      }
      return bits;
    }

    public boolean sameAs(Level o) {
      if (!rules.toLine().equals(o.rules.toLine())) {
        return false;
      }
      for (int i = 0; i < cells.length; i++) {
        if (!java.util.Arrays.equals(cells[i], o.cells[i])) {
          return false;
        }
      }
      return true;
    }

    /**
     * Bubbles that would fall the moment the level starts: not joined
     * to the top row through other bubbles.  [column][row] = true.
     */
    public boolean[][] floating() {
      int cols = LevelManager.NUM_COLS, rows = cells[0].length;
      boolean[][] held = new boolean[cols][rows];
      java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<int[]>();
      for (int i = 0; i < cols; i++) {
        if (cells[i][0] >= 0) {
          held[i][0] = true;
          todo.add(new int[] { i, 0 });
        }
      }
      while (!todo.isEmpty()) {
        int[] c = todo.poll();
        for (int[] n : neighbours(c[0], c[1])) {
          int x = n[0], y = n[1];
          if ((y >= 0) && (y < rows) && exists(x, y) && !held[x][y] &&
              (cells[x][y] >= 0)) {
            held[x][y] = true;
            todo.add(n);
          }
        }
      }
      boolean[][] out = new boolean[cols][rows];
      for (int i = 0; i < cols; i++) {
        for (int j = 0; j < rows; j++) {
          out[i][j] = (cells[i][j] >= 0) && !held[i][j];
        }
      }
      return out;
    }

    /**
     * A cell's six neighbours.  Odd rows are shifted half a bubble
     * right, so their column i sits between columns i-1 and i of the
     * rows above and below; an even row's column i sits between columns
     * i and i+1 of the odd rows.
     */
    static int[][] neighbours(int i, int j) {
      int a = ((j % 2) == 0) ? i : i - 1;
      int b = a + 1;
      return new int[][] { { i - 1, j }, { i + 1, j },
                           { a, j - 1 }, { b, j - 1 },
                           { a, j + 1 }, { b, j + 1 } };
    }
  }

  /** A pack: its id, name and levels. */
  public static final class Pack {
    public final String id;
    public String name;
    public final List<Level> levels = new ArrayList<Level>();

    Pack(String id, String name) {
      this.id   = id;
      this.name = name;
    }
  }

  private static File dir(Context context) {
    return context.getDir("packs", Context.MODE_PRIVATE);
  }

  /** The folder holding the packs (for backups). */
  public static File folder(Context context) {
    return dir(context);
  }

  public static boolean isUser(String id) {
    return (id != null) && id.matches("my[0-9]{1,9}");
  }

  public static File file(Context context, String id) {
    return new File(dir(context), id + ".txt");
  }

  /** Every user pack, oldest first (empty ones too). */
  public static List<String> ids(Context context) {
    List<Integer> nums = new ArrayList<Integer>();
    File[] files = dir(context).listFiles();
    if (files != null) {
      for (File f : files) {
        String n = f.getName();
        if (n.endsWith(".txt") && isUser(n.substring(0, n.length() - 4))) {
          nums.add(Integer.parseInt(n.substring(2, n.length() - 4)));
        }
      }
    }
    Collections.sort(nums);
    List<String> ids = new ArrayList<String>();
    for (int n : nums) {
      ids.add("my" + n);
    }
    return ids;
  }

  /** A new, empty pack; returns its id. */
  public static String create(Context context, String name) throws IOException {
    List<String> ids = ids(context);
    int next = 1;
    if (!ids.isEmpty()) {
      next = Integer.parseInt(ids.get(ids.size() - 1).substring(2)) + 1;
    }
    Pack p = new Pack("my" + next, name);
    save(context, p);
    return p.id;
  }

  public static Pack load(Context context, String id) throws IOException {
    return parse(id, readFile(file(context, id)), id);
  }

  /** Read a pack's text (as written by save, or any pack file). */
  static Pack parse(String id, byte[] data, String fallbackName) {
    String text = new String(data, StandardCharsets.UTF_8).replace("\r", "");
    String name = null;
    for (String line : text.split("\n")) {
      String s = line.trim();
      if (s.startsWith("#") && s.substring(1).trim().startsWith("name:")) {
        name = s.substring(s.indexOf(':') + 1).trim();
        break;
      }
    }
    Pack p = new Pack(id, ((name == null) || name.isEmpty()) ? fallbackName : name);
    if (!text.trim().isEmpty()) {
      LevelManager lm = new LevelManager(text.getBytes(StandardCharsets.UTF_8), 0);
      for (int n = 0; n < lm.getNumLevels(); n++) {
        Level l = new Level();
        byte[][] src = lm.getLevelAt(n);
        for (int i = 0; i < l.cells.length; i++) {
          System.arraycopy(src[i], 0, l.cells[i], 0, l.cells[i].length);
        }
        l.rules = lm.getRulesAt(n).copy();
        p.levels.add(l);
      }
    }
    return p;
  }

  /** The pack as text (the format of every pack file). */
  public static String toText(Pack p) {
    StringBuilder s = new StringBuilder();
    s.append("# name: ").append(p.name.replace("\n", " ").trim()).append("\n");
    for (Level l : p.levels) {
      s.append("\n");
      String rules = l.rules.toLine();
      if (!rules.isEmpty()) {
        s.append(rules).append("\n");
      }
      int rows = ROWS;
      for (int j = ROWS; j < l.cells[0].length; j++) {
        for (int i = 0; i < l.cells.length; i++) {
          if (l.cells[i][j] >= 0) rows = j + 1;
        }
      }
      for (int j = 0; j < rows; j++) {
        // "6   6   4 ..." ; odd rows (7 bubbles) indented by 2.
        StringBuilder row = new StringBuilder(((j % 2) == 1) ? "  " : "");
        for (int i = j % 2; i < LevelManager.NUM_COLS; i++) {
          if (i > (j % 2)) {
            row.append("   ");
          }
          byte b = l.cells[i][j];
          row.append((b >= 0) ? Character.forDigit(b, 10) : '-');
        }
        s.append(row).append("\n");
      }
    }
    return s.toString();
  }

  public static void save(Context context, Pack p) throws IOException {
    File f   = file(context, p.id);
    File tmp = new File(f.getPath() + ".tmp");
    try (OutputStream out = new FileOutputStream(tmp)) {
      out.write(toText(p).getBytes(StandardCharsets.UTF_8));
    }
    if (!tmp.renameTo(f)) {
      f.delete();
      if (!tmp.renameTo(f)) {
        throw new IOException("can't save " + f);
      }
    }
  }

  /**
   * After levels moved or were deleted (or one changed): keep each
   * level's best scores and the pack's progress with the right level.
   * <code>map[old]</code> = the new number, or -1 (gone or changed).
   */
  public static void remap(Context context, String id, int[] map, int count) {
    HighscoreDB db = null;
    try {
      db = new HighscoreDB(context, LevelPacks.dbName(id));
      db.remapLevels(map);
    } catch (RuntimeException e) {
      // No scores yet.
    } finally {
      if (db != null) db.close();
    }
    SharedPreferences sp = context.getSharedPreferences(
        FrozenBubble.PREFS_NAME, Context.MODE_PRIVATE);
    String levelKey = LevelPacks.key("level", id);
    String maxKey   = LevelPacks.key("levelMax", id);
    sp.edit()
      .putInt(levelKey, clamp(mapped(map, sp.getInt(levelKey, 0)), count))
      .putInt(maxKey,   clamp(mapped(map, sp.getInt(maxKey, 0)), count))
      .commit();
  }

  private static int mapped(int[] map, int level) {
    if ((level >= 0) && (level < map.length)) {
      return (map[level] >= 0) ? map[level] : level;
    }
    return level;
  }

  private static int clamp(int level, int count) {
    return Math.max(0, Math.min(level, count - 1));
  }

  /** Delete a pack, with its progress and best scores. */
  public static void delete(Context context, String id) {
    file(context, id).delete();
    context.deleteDatabase(LevelPacks.dbName(id));
    context.getSharedPreferences(FrozenBubble.PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .remove(LevelPacks.key("level", id))
        .remove(LevelPacks.key("levelMax", id))
        .commit();
    if (id.equals(LevelPacks.current(context))) {
      LevelPacks.setCurrent(context, LevelPacks.ORIGINAL);
    }
  }

  /** Not a level pack (import). */
  public static final class NotAPackException extends IOException {
    NotAPackException() {
      super("not a level pack");
    }
  }

  /**
   * Import a pack file (this app's, or any Frozen Bubble levels.txt) as
   * a new pack.  Returns its id.
   */
  public static String importPack(Context context, byte[] data, String fallbackName)
      throws IOException {
    if ((data == null) || (data.length > MAX_BYTES) ||
        !LevelManager.isValidLevelData(data)) {
      throw new NotAPackException();
    }
    Pack in = parse("tmp", data, fallbackName);
    if (in.levels.isEmpty()) {
      throw new NotAPackException();
    }
    String id = create(context, in.name);
    Pack p = new Pack(id, in.name);
    for (int i = 0; (i < in.levels.size()) && (i < MAX_LEVELS); i++) {
      p.levels.add(in.levels.get(i));
    }
    save(context, p);
    return id;
  }

  static byte[] readFile(File f) throws IOException {
    try (java.io.InputStream in = new java.io.FileInputStream(f)) {
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      int n;
      while ((n = in.read(buf)) > 0) {
        out.write(buf, 0, n);
        if (out.size() > MAX_BYTES) {
          throw new IOException("too big");
        }
      }
      return out.toByteArray();
    }
  }
}
