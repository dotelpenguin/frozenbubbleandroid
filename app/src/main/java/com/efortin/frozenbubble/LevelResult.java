/*
 *                 [[ Frozen-Bubble ]]
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * version 2 or 3, as published by the Free Software Foundation.
 */

package com.efortin.frozenbubble;

/**
 * A Puzzle level just won, for the "Level cleared!" popup: its shots,
 * time, par, stars and best score.
 */
public final class LevelResult {
  /** The level, 0-based. */
  public final int     level;
  public final int     shots;
  /** How long it took, in ms (0 if not known). */
  public final long    timeMs;
  /** The level's par (0: none, so no stars). */
  public final int     par;
  /** The level's best score in shots, this one included. */
  public final int     best;
  /** Better than every earlier clear of the level. */
  public final boolean newBest;

  public LevelResult(int level, int shots, long timeMs, int par, int best,
                     boolean newBest) {
    this.level   = level;
    this.shots   = shots;
    this.timeMs  = timeMs;
    this.par     = par;
    this.best    = best;
    this.newBest = newBest;
  }

  /** 1 to 3 stars (0 without a par), see LevelPacks.stars(). */
  public int stars() {
    return LevelPacks.stars(shots, par);
  }
}
