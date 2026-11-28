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

import org.jfedor.frozenbubble.Effects;
import org.jfedor.frozenbubble.FrozenBubble;

import android.content.Context;
import android.os.PowerManager;

/**
 * Demo mode: after a while with nothing touched on the main menu, the
 * Expert CPU plays Arcade, dimmed, behind the menu (see HomeScreen).
 * Any tap stops it.  A demo game never saves, scores or counts in
 * Stats, plays no sound effects and doesn't vibrate.
 */
public final class DemoMode {
  private DemoMode() {}

  /** Options key: Options > Gameplay > Demo Mode (on by default). */
  public static final String KEY = "demo_mode_option";

  /** How long the main menu sits untouched before the demo starts. */
  public static final long IDLE_MS = 30000;

  /** The dark layer over the demo game, under the menu buttons. */
  public static final int DIM_COLOR = 0x99000000;   // 60% black

  /** How long a finished demo game stays on screen before the next. */
  public static final long GAME_OVER_MS = 3000;

  private static volatile boolean sRunning = false;
  private static boolean sArcadeWas = false;

  /** @return <code>true</code> while a demo game is playing. */
  public static boolean running() {
    return sRunning;
  }

  /**
   * @return <code>true</code> when the demo may start: switched on in
   * Options, and the phone isn't in Battery Saver.
   */
  public static boolean allowed(Context context) {
    if (!Prefs.get(context).getBoolean(KEY, true)) {
      return false;
    }
    try {
      PowerManager pm = context.getSystemService(PowerManager.class);
      return (pm == null) || !pm.isPowerSaveMode();
    } catch (RuntimeException e) {
      return true;
    }
  }

  /** Before the demo's game view is made. */
  public static void begin() {
    if (sRunning) {
      return;
    }
    sRunning   = true;
    // The game reads the mode from here (an Arcade game, 1 player).
    sArcadeWas = FrozenBubble.arcadeGame;
    FrozenBubble.arcadeGame = true;
    Stats.setSuspended(true);
    Effects.setQuiet(true);
  }

  /** After the demo's game view has been cleaned up. */
  public static void end() {
    if (!sRunning) {
      return;
    }
    FrozenBubble.arcadeGame = sArcadeWas;
    Stats.setSuspended(false);
    Effects.setQuiet(false);
    sRunning = false;
  }
}
