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
 *
 * This program is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to:
 * Free Software Foundation, Inc.
 * 675 Mass Ave
 * Cambridge, MA 02139, USA
 *
 * Artwork:
 *    Alexis Younes <73lab at free.fr>
 *      (everything but the bubbles)
 *    Amaury Amblard-Ladurantie <amaury at linuxfr.org>
 *      (the bubbles)
 *
 * Soundtrack:
 *    Matthias Le Bidan <matthias.le_bidan at caramail.com>
 *      (the three musics and all the sound effects)
 *
 * Design & Programming:
 *    Guillaume Cottenceau <guillaume.cottenceau at free.fr>
 *      (design and manage the project, whole Perl sourcecode)
 *
 * Java version:
 *    Glenn Sanson <glenn.sanson at free.fr>
 *      (whole Java sourcecode, including JIGA classes
 *             http://glenn.sanson.free.fr/jiga/)
 *
 * Android port:
 *    Pawel Aleksander Fedorynski <pfedor@fuw.edu.pl>
 *    Eric Fortin <videogameboy76 at yahoo.com>
 *    Copyright (c) Google Inc.
 *
 *          [[ http://glenn.sanson.free.fr/fb/ ]]
 *          [[ http://www.frozen-bubble.org/   ]]
 */

package org.jfedor.frozenbubble;

import java.util.Random;
import java.util.Vector;

import android.os.Bundle;

public class LevelManager {

  /*
   * Level row and column definitions.
   */
  public static final int LANES    = 15;
  public static final int MAX_ROWS = 15;
  public static final int NUM_COLS = 8;
  public static final int NUM_ROWS = 13;
  public static final int VS_ROWS  = 5;

  /*
   * Level difficulty (number of bubble colors) definitions.
   */
  public static final int EASY     = 4;
  public static final int NORMAL   = 5;
  public static final int MODERATE = 6;
  public static final int HARD     = 7;
  public static final int INSANE   = 8;
  /**
   * Arcade only, after Insane: Insane's 8 colours, rows coming in
   * faster, no swapping bubbles, score ×4.  Its own value (not a 9th
   * colour): use colours() for the number of colours.
   */
  public static final int LUDICROUS = 9;

  public static final String[] DifficultyStrings = {
    "frozen bubble",
    "frozen bubble",
    "frozen bubble",
    "frozen bubble",
    "easy",
    "normal",
    "medium",
    "hard",
    "insane",
    "ludicrous"
  };

  /** The number of bubble colours for a difficulty (Ludicrous: 8). */
  public static int colours(int difficulty) {
    return Math.max(EASY, Math.min(INSANE, difficulty));
  }

  /** The Arcade score multiplier, in halves: Easy 2 (×1) ... Insane 6
   *  (×3), Ludicrous 8 (×4). */
  public static int scoreHalves(int difficulty) {
    return (difficulty >= LUDICROUS) ? 8 : (colours(difficulty) - 2);
  }

  private boolean randomMode;
  private long randomSeed;
  private int  currentLevel;
  private int  rowOffset;
  private Vector<byte[][]> levelList;
  private Vector<Rules>    rulesList = new Vector<Rules>();

  /**
   * A Puzzle level's rules, from "#" lines in the level text (which
   * older versions skip, so files stay compatible).  At the top of a
   * pack, "# drop: off" / "# shots: 20" set its defaults; just before a
   * level, "# level: drop=off shots=20 par=12" sets that level's.
   */
  public static final class Rules {
    /** The ceiling comes down every 8 bubbles (as always). */
    public boolean drop  = true;
    /** Fail the level after this many shots (0: no limit). */
    public int     shots = 0;
    /** Shots for 3 stars (0: none). */
    public int     par   = 0;

    public Rules copy() {
      Rules r = new Rules();
      r.drop  = drop;
      r.shots = shots;
      r.par   = par;
      return r;
    }

    /** Read "drop=off shots=20 par=12" (or "drop: off") into these. */
    public void read(String text) {
      java.util.regex.Matcher m = java.util.regex.Pattern.compile(
          "(drop|shots|par)\\s*[=:]\\s*([A-Za-z0-9]+)").matcher(text);
      while (m.find()) {
        String v = m.group(2).toLowerCase(java.util.Locale.ROOT);
        try {
          switch (m.group(1)) {
            case "drop":
              drop = !(v.equals("off") || v.equals("no") || v.equals("0"));
              break;
            case "shots":
              shots = Math.max(0, Math.min(999, Integer.parseInt(v)));
              break;
            case "par":
              par = Math.max(0, Math.min(999, Integer.parseInt(v)));
              break;
          }
        } catch (NumberFormatException e) {
          // Ignore a bad value.
        }
      }
    }

    /** The "# level:" line for these rules ("" if all are defaults). */
    public String toLine() {
      StringBuilder s = new StringBuilder();
      if (!drop)      s.append(" drop=off");
      if (shots > 0)  s.append(" shots=").append(shots);
      if (par > 0)    s.append(" par=").append(par);
      return (s.length() == 0) ? "" : "# level:" + s;
    }
  }

  /** The rules of a level that sets none (do not change). */
  public static final Rules DEFAULTS = new Rules();

  public void saveState(Bundle map) {
    map.putInt("LevelManager-currentLevel", currentLevel);
    map.putInt("LevelManager-rowOffset", rowOffset);
  }

  public void restoreState(Bundle map) {
    currentLevel = map.getInt("LevelManager-currentLevel");
    rowOffset = map.getInt("LevelManager-rowOffset");
  }

  /**
   * Constructor used to provide randomly generated levels.
   * @param seed - the random bubble generation seed.
   * @param difficulty - the number of different bubble colors to
   * generate.  Higher numbers make the level more difficult to play.
   * Use the static difficulty values defined in this class to set the
   * level difficulty, e.g. <code>EASY</code>, <code>HARD</code>, etc.
   */
  public LevelManager(long seed, int difficulty) {
    randomMode   = true;
    randomSeed   = seed;
    currentLevel = difficulty;
    if (FrozenBubble.arcadeGame) {
      rowOffset = 1;
    }
    else {
      rowOffset = 0;
    }
    if (currentLevel < EASY)
      currentLevel = EASY;
    else if (currentLevel > LUDICROUS) {
      currentLevel = LUDICROUS;
    }
    levelList = new Vector<byte[][]>();
    levelList.addElement(getLevel(null));
  }

  /**
   * Constructor used to parse levels provided via a formatted array.
   * @param levels - the byte array containing the level information.
   * @param startingLevel - the current level starting index.
   */
  public LevelManager(byte[] levels, int startingLevel) {
    randomMode = false;
    randomSeed = 0;
    currentLevel = startingLevel;
    rowOffset = 0;
    levelList = new Vector<byte[][]>();
    /*
     * Levels are separated by blank lines.  "#" lines are comments,
     * holding the pack's and each level's rules (see Rules).
     */
    Rules         defaults = new Rules();
    Rules         pending  = null;
    StringBuilder block    = new StringBuilder();
    for (String line : (new String(levels).replace("\r", "") + "\n\n")
                           .split("\n", -1)) {
      String s = line.trim();
      if (s.startsWith("#")) {
        String c = s.substring(1).trim();
        if (c.startsWith("level:")) {
          if (pending == null) {
            pending = defaults.copy();
          }
          pending.read(c.substring(6));
        }
        else if (c.startsWith("drop:") || c.startsWith("shots:")) {
          defaults.read(c);
        }
      }
      else if (s.isEmpty()) {
        if (block.length() > 0) {
          levelList.addElement(getLevel(block.toString()));
          rulesList.addElement((pending != null) ? pending : defaults.copy());
          pending = null;
          block.setLength(0);
        }
      }
      else {
        block.append(s).append('\n');
      }
    }

    if ((currentLevel < 0) || (currentLevel >= levelList.size())) {
      currentLevel = 0;
    }
  }

  /**
   * Check level data sent by another app (a level editor) before using
   * it.
   * @return <code>true</code> if it is a sensible size, holds at least
   * one level, and every level has at least one bubble.
   */
  /** The number of levels in the level set. */
  public int getNumLevels() {
    return levelList.size();
  }

  public static boolean isValidLevelData(byte[] levels) {
    if ((levels == null) || (levels.length == 0) ||
        (levels.length > MAX_LEVEL_DATA)) {
      return false;
    }
    try {
      Vector<byte[][]> list = new LevelManager(levels, 0).levelList;
      if (list.isEmpty()) {
        return false;
      }
      for (byte[][] level : list) {
        if (!hasBubble(level)) {
          return false;
        }
      }
      return true;
    } catch (RuntimeException e) {
      return false;
    }
  }

  private static boolean hasBubble(byte[][] level) {
    for (byte[] column : level) {
      for (byte cell : column) {
        if (cell >= 0) {
          return true;
        }
      }
    }
    return false;
  }

  /** Largest level pack accepted from another app (about 7000 levels). */
  private static final int MAX_LEVEL_DATA = 1024 * 1024;

  private byte[][] getLevel(String data) {
    byte[][] temp = new byte[NUM_COLS][NUM_ROWS - 1];

    for (int j = 0; j < (NUM_ROWS - 1); j++) {
      for (int i = 0; i < NUM_COLS; i++) {
        temp[i][j] = -1;
      }
    }

    if (!randomMode) {
      int tempX = 0;
      int tempY = 0;

      for (int i=0 ; i<data.length() ; i++) {
        if (data.charAt(i) >= 48 && data.charAt(i) <= 55) {
          temp[tempX][tempY] = (byte)(data.charAt(i) - 48);
          tempX++;
        }
        else if (data.charAt(i) == 45) {
          temp[tempX][tempY] = -1;
          tempX++;
        }

        if (tempX == NUM_COLS) {
          tempY++;

          if (tempY == NUM_ROWS - 1) {
            return temp;
          }

          tempX = tempY % 2;
        }
      }
    }
    else {
      Random rand = new Random(randomSeed);
      for (int j = 0; j < VS_ROWS; j++) {
        for (int i = 0; i < NUM_COLS; i++) {
          temp[i][j] = (byte)rand.nextInt(colours(currentLevel));
        }
        if (FrozenBubble.arcadeGame) {
          rowOffset = (rowOffset + 1) % 2;
        }
      }
      randomSeed = rand.nextInt();
    }
    return temp;
  }

  public byte[] getNewRow(BubbleSprite[][] grid) {
    byte[] tempRow = new byte[NUM_COLS];
    Random rand    = new Random(randomSeed);

    for (int column = 0; column < NUM_COLS; column++) {
      tempRow[column] = (byte)rand.nextInt(colours(currentLevel));
    }

    if (FrozenBubble.arcadeGame) {
      rowOffset = (rowOffset + 1) % 2;
    }
    randomSeed = rand.nextInt();
    return tempRow;
  }

  public int getRowOffset() {
    return rowOffset;
  }

  /** A level's bubbles ([x][y], -1 = empty), e.g. for a preview. */
  public byte[][] getLevelAt(int index) {
    if (!randomMode && (index >= 0) && (index < levelList.size())) {
      return levelList.elementAt(index);
    }
    return null;
  }

  public byte[][] getCurrentLevel() {
    if (!randomMode) {
      if (currentLevel < levelList.size()) {
        return (byte[][])levelList.elementAt(currentLevel);
      }
    }
    else {
      if (FrozenBubble.arcadeGame) {
        rowOffset = VS_ROWS % 2;
      }
      return (byte[][])levelList.elementAt(0);
    }
    return null;
  }

  public void goToNextLevel() {
    if (!randomMode) {
      currentLevel++;
      if (currentLevel >= levelList.size()) {
        currentLevel = 0;
      }
    }
    else {
      levelList.clear();
      levelList.addElement(getLevel(null));
    }
  }

  public void goToFirstLevel() {
    if (!randomMode) {
      currentLevel = 0;
    }
  }

  public int getLevelIndex() {
    return currentLevel;
  }

  /** The rules of a level (defaults for Arcade and 2 Player). */
  public Rules getRulesAt(int index) {
    if (!randomMode && (index >= 0) && (index < rulesList.size())) {
      return rulesList.elementAt(index);
    }
    return DEFAULTS;
  }

  public Rules getCurrentRules() {
    return getRulesAt(randomMode ? -1 : currentLevel);
  }
}
