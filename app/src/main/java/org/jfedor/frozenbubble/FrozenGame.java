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

import org.gsanson.frozenbubble.MalusBar;

import android.graphics.Canvas;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.Log;

import com.efortin.frozenbubble.CRC16;
import com.efortin.frozenbubble.HighscoreManager;
import com.efortin.frozenbubble.NetworkManager;
import com.efortin.frozenbubble.VirtualInput;

public class FrozenGame extends GameScreen {
  /*
   * The "PAUSE" panel sits at the top of the playfield, just under the
   * compressor bar, so the pause menu can open below it.
   */
  // Centered on the playfield, as in the original game.
  public static final int PAUSED_PANEL_Y      = 190;
  public static final int PAUSED_PANEL_HEIGHT = 116;
  private final int[] columnX = {190, 206, 222, 238, 254,
                                 270, 286, 302, 318, 334,
                                 350, 366, 382, 398, 414};

  public final static int HORIZONTAL_MOVE = 0;
  public final static int FIRE            = 1;

  public final static double LAUNCH_DIRECTION_MIN_STEP = 0.25d;
  public final static double LAUNCH_DIRECTION_STEP     = 0.5d;
  public final static double MIN_LAUNCH_DIRECTION      = 1.0d;
  public final static double START_LAUNCH_DIRECTION    = 20.0d;
  public final static double MAX_LAUNCH_DIRECTION      = 39.0d;

  public final static int KEY_UP    = 38;
  public final static int KEY_LEFT  = 37;
  public final static int KEY_RIGHT = 39;
  public final static int KEY_SHIFT = 16;

  public static final int HURRY_ME_TIME = 480;
  public static final int RELEASE_TIME  = 300;

  double launchBubblePosition;
  LaunchBubbleSprite launchBubble;

  int currentColor;
  int nextColor;
  int newNextColor;
  ImageSprite nextBubble;

  BmpWrap          gameLost;
  BmpWrap          gameWon;
  BmpWrap          penguins;
  BmpWrap[]        bubbles;
  BmpWrap[]        bubblesBlind;
  BmpWrap[]        frozenBubbles;
  BmpWrap[]        targetedBubbles;
  BubbleSprite     movingBubble;
  BubbleManager    bubbleManager;
  BubbleSprite[][] bubblePlay;
  BubbleSprite[]   scrolling;
  Compressor       compressor;
  Drawable         launcher;
  LevelManager     levelManager;
  HighscoreManager highscoreManager;
  ImageSprite      pauseButtonSprite;
  ImageSprite      playButtonSprite;
  ImageSprite      pausedSprite;
  MalusBar         malusBar;
  NetworkManager   networkManager;
  PenguinSprite    penguin;
  Random           random;
  SoundManager     soundManager;

  Vector<Sprite> falling;
  Vector<Sprite> goingUp;
  Vector<Sprite> jumping;

  BmpWrap bubbleBlink;
  int blinkDelay;

  ImageSprite hurrySprite;
  int hurryTime;

  boolean endOfGame;
  /*
   * Puzzle (one player, not Arcade): no "winner" panel waiting for a
   * tap; after a short moment for the last bubbles to fall, the game
   * moves on by itself and the "Level cleared!" popup shows the stars
   * and stats.  Counts the game steps since the level was won.
   */
  private static final int PUZZLE_WIN_STEPS = 20;   // 0.8 s
  private int puzzleWinSteps = -1;
  boolean frozenify;
  boolean isArcade;
  boolean isRemote;

  /*
   * Optional bubble and screen effects (visual only).  Only the player
   * on this phone gets the aiming guide, screen shake and vibration.
   */
  private Effects effects     = null;
  private boolean localPlayer = true;
  boolean readyToFire;
  boolean swapPressed;
  gameEnum playResult;
  short gridChecksum;
  int fixedBubbles;
  int frozenifyX, frozenifyY;
  int nbBubbles;
  int player;
  int sendToOpponent;

  public FrozenGame(BmpWrap[] bubbles_arg,
                    BmpWrap[] bubblesBlind_arg,
                    BmpWrap[] frozenBubbles_arg,
                    BmpWrap[] targetedBubbles_arg,
                    BmpWrap bubbleBlink_arg,
                    BmpWrap gameWon_arg,
                    BmpWrap gameLost_arg,
                    BmpWrap gamePaused_arg,
                    BmpWrap hurry_arg,
                    BmpWrap pauseButton_arg,
                    BmpWrap playButton_arg,
                    BmpWrap penguins_arg,
                    BmpWrap compressorHead_arg,
                    BmpWrap compressor_arg,
                    MalusBar malusBar_arg,
                    Drawable launcher_arg,
                    SoundManager soundManager_arg,
                    LevelManager levelManager_arg,
                    HighscoreManager highscoreManager_arg,
                    NetworkManager networkManager_arg,
                    VirtualInput input_arg) {
    random               = new Random(System.currentTimeMillis());
    launcher             = launcher_arg;
    penguins             = penguins_arg;
    bubbles              = bubbles_arg;
    bubblesBlind         = bubblesBlind_arg;
    frozenBubbles        = frozenBubbles_arg;
    targetedBubbles      = targetedBubbles_arg;
    bubbleBlink          = bubbleBlink_arg;
    gameWon              = gameWon_arg;
    gameLost             = gameLost_arg;
    soundManager         = soundManager_arg;
    levelManager         = levelManager_arg;
    highscoreManager     = highscoreManager_arg;
    networkManager       = networkManager_arg;
    malusBar             = malusBar_arg;
    playResult           = gameEnum.PLAYING;
    launchBubblePosition = START_LAUNCH_DIRECTION;
    readyToFire          = false;
    swapPressed          = false;

    /*
     * Initialize game modifier variables.
     */
    if (input_arg != null) {
      player    = input_arg.playerID;
      isRemote  = input_arg.isRemote;
    }
    else {
      player    = VirtualInput.PLAYER1;
      isRemote  = false;
    }
    localPlayer = (input_arg == null) ||
                  (!input_arg.isRemote && !input_arg.isCPU);
    effects     = new Effects(this, localPlayer);

    isArcade = FrozenBubble.arcadeGame;

    /*
     * Create objects for all the game graphics.
     */
    if (pauseButton_arg != null) {
      pauseButtonSprite = new ImageSprite(pauseButtonRect(), pauseButton_arg);
      this.addSprite(pauseButtonSprite);
    }
    else {
      pauseButtonSprite = null;
    }

    if (playButton_arg != null) {
      playButtonSprite = new ImageSprite(pauseButtonRect(), playButton_arg);
    }
    else {
      playButtonSprite  = null;
    }

    penguin = new PenguinSprite(getPenguinRect(player), penguins_arg, random);
    this.addSprite(penguin);

    compressor   = new Compressor(compressorHead_arg, compressor_arg);
    if (ludicrous()) {
      compressor.setSpeed(LUDICROUS_SPEED);
    }
    hurrySprite  = new ImageSprite(new Rect(203, 265, 203 + 240, 265 + 90),
                                   hurry_arg);
    pausedSprite = new ImageSprite(new Rect(152, PAUSED_PANEL_Y, 337, 116),
                                   gamePaused_arg);

    if (malusBar != null)
      this.addSprite(malusBar);

    falling = new Vector<Sprite>();
    goingUp = new Vector<Sprite>();
    jumping = new Vector<Sprite>();

    bubblePlay    = new BubbleSprite[LevelManager.NUM_COLS]
                                    [LevelManager.NUM_ROWS];
    scrolling     = new BubbleSprite[LevelManager.NUM_COLS];
    bubbleManager = new BubbleManager(bubbles);

    /*
     * Load the current level to the bubble play grid.
     */
    byte[][] currentLevel = levelManager.getCurrentLevel();
    if (currentLevel == null) {
      //Log.i("frozen-bubble", "Level not available.");
      return;
    }

    for (int j = 0; j < (LevelManager.NUM_ROWS - 1); j++) {
      for (int i = j%2; i < LevelManager.NUM_COLS; i++) {
        if (currentLevel[i][j] != -1) {
          BubbleSprite newOne = new BubbleSprite(
            new Rect(190+i*32-(j%2)*16, 44+j*28, 32, 32),
            currentLevel[i][j],
            bubbles[currentLevel[i][j]], bubblesBlind[currentLevel[i][j]],
            frozenBubbles[currentLevel[i][j]], bubbleBlink, bubbleManager,
            soundManager, this);
          bubblePlay[i][j] = newOne;
          this.addSprite(newOne);
        }
      }
    }

    if (isArcade) {
      addScrollRow();
    }

    /*
     * Initialize the launch bubbles.
     */
    currentColor = bubbleManager.nextBubbleIndex(random);
    nextColor    = bubbleManager.nextBubbleIndex(random);

    if (FrozenBubble.getColorMode() == FrozenBubble.GAME_NORMAL) {
      nextBubble = new ImageSprite(new Rect(302, 440, 302 + 32, 440 + 32),
                                   bubbles[nextColor]);
    }
    else {
      nextBubble = new ImageSprite(new Rect(302, 440, 302 + 32, 440 + 32),
                                   bubblesBlind[nextColor]);
    }

    this.addSprite(nextBubble);
    launchBubble = new LaunchBubbleSprite(currentColor, 
                                          launchBubblePosition,
                                          launcher, bubbles, bubblesBlind);
    this.spriteToBack(launchBubble);

    /*
     * Initialize game metrics.
     */
    nbBubbles      = 0;
    sendToOpponent = 0;
  }

  public FrozenGame(BmpWrap[] bubbles_arg,
                    BmpWrap[] bubblesBlind_arg,
                    BmpWrap[] frozenBubbles_arg,
                    BmpWrap[] targetedBubbles_arg,
                    BmpWrap bubbleBlink_arg,
                    BmpWrap gameWon_arg,
                    BmpWrap gameLost_arg,
                    BmpWrap gamePaused_arg,
                    BmpWrap hurry_arg,
                    BmpWrap penguins_arg,
                    BmpWrap compressorHead_arg,
                    BmpWrap compressor_arg,
                    Drawable launcher_arg,
                    SoundManager soundManager_arg,
                    LevelManager levelManager_arg,
                    HighscoreManager highscoreManager_arg) {
    this(bubbles_arg, bubblesBlind_arg, frozenBubbles_arg, targetedBubbles_arg,
         bubbleBlink_arg, gameWon_arg, gameLost_arg, gamePaused_arg, hurry_arg,
         null, null, penguins_arg, compressorHead_arg, compressor_arg, null,
         launcher_arg, soundManager_arg, levelManager_arg, highscoreManager_arg,
         null, null);
  }

  public void addAttackBubbles(int attackBubbles) {
    sendToOpponent += attackBubbles;
  }

  public void addFallingBubble(BubbleSprite sprite) {
    if (malusBar != null)
      malusBar.releaseTime = 0;
    sendToOpponent++;
    spriteToFront(sprite);
    falling.addElement(sprite);
  }

  public void addJumpingBubble(BubbleSprite sprite) {
    spriteToFront(sprite);
    jumping.addElement(sprite);
  }

  private void addScrollRow() {
    byte[] newRow = levelManager.getNewRow(bubblePlay);
    int colIdx = (levelManager.getRowOffset() + 1) % 2;
    int rowMove = (int) compressor.getMoveDown();
    for (int column = 0; column < LevelManager.NUM_COLS; column++) {
      scrolling[column] = null;
    }
    for (int column = colIdx; column < LevelManager.NUM_COLS; column++) {
      if (newRow[column] != -1) {
        int color = newRow[column];
        BubbleSprite tempBubble = new BubbleSprite(
          new Rect(columnX[colIdx], 44 - 28 + rowMove, 32, 32),
          color, bubbles[color], bubblesBlind[color], frozenBubbles[color],
          bubbleBlink, bubbleManager, soundManager, this);
        tempBubble.setIced(true);   // can't be hit until it joins the field
        scrolling[column] = tempBubble;
        this.addSprite(tempBubble);
        this.spriteToBack(tempBubble);
      }
      colIdx += 2;
    }
  }

  private void blinkLine(int number) {
    int move = number%2;
    int column = (number+1) >> 1;

    for (int i = move; i < LevelManager.NUM_ROWS; i++) {
      if (bubblePlay[column][i] != null) {
        bubblePlay[column][i].blink();
      }
    }
  }

  public void calculateGridChecksum() {
    CRC16 gridCRC = new CRC16(0);

    for (int i = 0; i < LevelManager.NUM_COLS; i++) {
      for (int j = 0; j < (LevelManager.NUM_ROWS - 1); j++) {
        if (bubblePlay[i][j] != null) {
          gridCRC.update(bubblePlay[i][j].getColor());
        }
      }
    }

    gridChecksum = (short) gridCRC.getValue();
  }

  private boolean checkLost() {
    boolean lost = false;

    if (!endOfGame) {
      if (movingBubble != null) {
        if (movingBubble.fixed() && !movingBubble.released() &&
            (movingBubble.getSpritePosition().y >= 380)) {
          lost = true;
        }
      }

      // Out of shots (a level's "shots" rule) with bubbles still left.
      int maxShots = rules().shots;
      if ((maxShots > 0) && (nbBubbles >= maxShots) &&
          (movingBubble != null) && movingBubble.fixed() &&
          (bubbleManager.countBubbles() > 0)) {
        lost = true;
      }

      int steps = compressor.getSteps();

      for (int i = 0; i < LevelManager.NUM_COLS; i++) {
        if (bubblePlay[i][(LevelManager.NUM_ROWS - 1) - steps] != null) {
          lost = true;
          break;
        }
      }

      if (lost) {
        penguin.updateState(PenguinSprite.STATE_GAME_LOST);
        if (highscoreManager != null) {
          if (isArcade) {
            highscoreManager.endLevel(nbBubbles, score);
          }
          else {
            highscoreManager.lostLevel();
          }
        }
        playResult = gameEnum.LOST;
        endOfGame = true;
        initFrozenify();
        soundManager.playSound("lose", R.raw.lose);
        effects().onLost();
      }
    }

    return playResult == gameEnum.LOST;
  }

  /** This Puzzle level's rules (defaults in Arcade and 2 Player). */
  /** Ludicrous: how much faster the Arcade rows come in (tune). */
  public static final float LUDICROUS_SPEED = 1.18f;

  /**
   * A one player Arcade game at Ludicrous: rows come in faster and the
   * bubbles can't be swapped.
   */
  public boolean ludicrous() {
    return isArcade && (malusBar == null) && (levelManager != null) &&
           (levelManager.getLevelIndex() >= LevelManager.LUDICROUS);
  }

  /** How long the "no swapping" sign shows after a try, in steps. */
  public static final int SWAP_DENIED_TIME = 25;
  /** The frozen next bubble's shake after a swap try, x per step. */
  private static final int[] SWAP_SHAKE = { -3, 3, -3, 2, -2, 1, 0 };
  private int swapDeniedAge = SWAP_DENIED_TIME;

  /** Steps since a swap was refused (SWAP_DENIED_TIME or more: none). */
  public int getSwapDeniedAge() {
    return swapDeniedAge;
  }

  public LevelManager.Rules rules() {
    if (isArcade || (malusBar != null) || (levelManager == null)) {
      return LevelManager.DEFAULTS;
    }
    return levelManager.getCurrentRules();
  }

  /** Shots left under the level's limit (-1: no limit). */
  public int shotsLeft() {
    int max = rules().shots;
    return (max > 0) ? Math.max(0, max - nbBubbles) : -1;
  }

  public void clampLaunchPosition() {
    if (launchBubblePosition < MIN_LAUNCH_DIRECTION) {
      launchBubblePosition = MIN_LAUNCH_DIRECTION;
    }
    if (launchBubblePosition > MAX_LAUNCH_DIRECTION) {
      launchBubblePosition = MAX_LAUNCH_DIRECTION;
    }
  }

  public void deleteFallingBubble(BubbleSprite sprite) {
    removeSprite(sprite);
    falling.removeElement(sprite);
  }

  /**
   * Remove the designated goingUp bubble sprite from the vector of
   * attack bubbles because it is now inserted into the game grid.  The
   * sprite is not removed from the vector of all sprites in the game
   * because it has been added to the play field.
   * @param sprite - the attack bubble inserted into the game grid.
   */
  public void deleteGoingUpBubble(BubbleSprite sprite) {
    goingUp.removeElement(sprite);
  }

  public void deleteJumpingBubble(BubbleSprite sprite) {
    removeSprite(sprite);
    jumping.removeElement(sprite);
  }

  private void finishFrozenify() {
    if (isArcade) {
      for (int column = 0; column < LevelManager.NUM_COLS; column++) {
        if (scrolling[column] != null) {
          this.spriteToBack(scrolling[column]);
          scrolling[column].frozenify();
        }
      }
    }
    frozenify = false;
    this.addSprite(new ImageSprite(new Rect(152, 190, 337, 116),
                                   gameLost));
    soundManager.playSound("noh", R.raw.noh);
  }

  private void frozenify() {
    frozenifyX--;
    if (frozenifyX < 0) {
      frozenifyX = LevelManager.NUM_COLS - 1;
      frozenifyY--;

      if (frozenifyY < 0) {
        finishFrozenify();
        return;
      }
    }

    while ((bubblePlay[frozenifyX][frozenifyY] == null) && (frozenifyY >= 0)) {
      frozenifyX--;
      if (frozenifyX < 0) {
        frozenifyX = LevelManager.NUM_COLS - 1;
        frozenifyY--;

        if (frozenifyY < 0) {
          finishFrozenify();
          return;
        }
      }
    }

    this.spriteToBack(bubblePlay[frozenifyX][frozenifyY]);
    bubblePlay[frozenifyX][frozenifyY].frozenify();

    this.spriteToBack(launchBubble);
  }

  public int getAttackBarBubbles() {
    return malusBar.getAttackBarBubbles();
  }

  public int getCompressorSteps() {
    return compressor.getSteps();
  }

  public int getCurrentColor() {
    return currentColor;
  }

  public gameEnum getGameResult() {
    return playResult;
  }

  public BubbleSprite[][] getGrid() {
    return bubblePlay;
  }

  public double getMoveDown() {
    return compressor.getMoveDown();
  }

  public int getNewNextColor() {
    return newNextColor;
  }

  public int getNextColor() {
    return nextColor;
  }

  public boolean getOkToFire() {
    return (movingBubble == null) && (playResult == gameEnum.PLAYING) &&
           ((goingUp.size() == 0) || (networkManager == null)) && readyToFire;
  }

  private Rect getPenguinRect(int player) {
    if (player == 1)
      return new Rect(361, 436, 361 + PenguinSprite.PENGUIN_WIDTH - 2,
                      436 + PenguinSprite.PENGUIN_HEIGHT - 2);
    else
      return new Rect(221, 436, 221 + PenguinSprite.PENGUIN_WIDTH - 2,
                      436 + PenguinSprite.PENGUIN_HEIGHT - 2);
  }

  public double getPosition() {
    return launchBubblePosition;
  }

  public Random getRandom() {
    return random;
  }

  /**
   * Arcade: the extra downward offset (0 to 1 game pixel) to draw the
   * bubbles fixed in the field with, so the field slides down smoothly
   * (see Compressor.scrollFraction()).  0 in other modes.
   */
  float scrollShift() {
    if (!isArcade || (compressor == null)) {
      return 0f;
    }
    return compressor.scrollFraction(Sprite.interpolationAlpha());
  }

  public int getRowOffset() {
    return levelManager.getRowOffset();
  }

  /**
   * Obtain this player's <code>sendToOpponent</code> value, which is
   * the number of attack bubbles to add to the opponent's attack bar.
   * @return The number of attack bubbles to add to the opponent's
   * attack bar.
   */
  public int getSendToOpponent() {
    return sendToOpponent;
  }

  private void initFrozenify() {
    ImageSprite freezeLaunchBubble =
      new ImageSprite(new Rect(301, 389, 34, 42), frozenBubbles[currentColor]);
    ImageSprite freezeNextBubble =
      new ImageSprite(new Rect(301, 439, 34, 42), frozenBubbles[nextColor]);

    this.addSprite(freezeLaunchBubble);
    this.addSprite(freezeNextBubble);

    frozenifyX = LevelManager.NUM_COLS;
    frozenifyY = LevelManager.NUM_ROWS - 1;
    frozenify  = true;
  }

  /**
   * Lower the bubbles in play and drop the compressor a step.
   * @param playSound - <code>true</code> to play the compression sound.
   */
  public void lowerCompressor(boolean playSound) {
    fixedBubbles = 0;

    if (isArcade) {
      return;
    }

    if (playSound) {
      soundManager.playSound("newroot_solo", R.raw.newroot_solo);
    }

    for (int i = 0; i < LevelManager.NUM_COLS; i++) {
      for (int j = 0; j < (LevelManager.NUM_ROWS - 1); j++) {
        if (bubblePlay[i][j] != null) {
          bubblePlay[i][j].moveDown();

          if ((bubblePlay[i][j].getSpritePosition().y >= 380) && !endOfGame) {
            penguin.updateState(PenguinSprite.STATE_GAME_LOST);
            if (highscoreManager != null)
              highscoreManager.lostLevel();
            playResult = gameEnum.LOST;
            endOfGame = true;
            initFrozenify();
            soundManager.playSound("lose", R.raw.lose);
            effects().onLost();
          }
        }
      }
    }

    compressor.moveDown();
    effects().onCeilingDown();
  }

  /** The optional visual effects for this player's game. */
  Effects effects() {
    if (effects == null) {
      effects = new Effects(this, localPlayer);
    }
    return effects;
  }

  /** Advance the visual effects by one game step. */
  public void tickEffects() {
    effects().tick();
    tickScore();
  }

  /*
   * Arcade scoring.  Points only come from clearing bubbles:
   *   popped:  10 each (3 or more of a colour, with the bubble shot);
   *   dropped: 20 each, more for bigger drops (x1.8 for 4, x3 for 10).
   * Clearing on shots in a row builds a combo, x1, x1.5, x2 ... up to
   * x3; a shot that just sticks resets it.  The difficulty multiplies
   * it all: Easy x1, Normal x1.5, Medium x2, Hard x2.5, Insane x3.
   */
  public static final int COMBO_MAX     = 5;   // x3

  /*
   * The pause / play button.  1 player: bottom right, on the igloo (at
   * the bottom left the level sign covered it), mirroring the back
   * button at the top right.  2 player: where it always was.
   */
  public static final int PAUSE_BUTTON_X    = 447;
  public static final int PAUSE_BUTTON_Y    = 444;
  public static final int PAUSE_BUTTON_2P_X = 167;
  /** How long the "+points" and combo texts show, in game steps. */
  public static final int SCORE_FX_TIME = 30;
  /**
   * How long a "+points" pop stays, in game steps (40 ms): 2.4 s, so
   * it can be read after the bubbles fall (was SCORE_FX_TIME, 1.2 s).
   */
  public static final int POPUP_FX_TIME = 60;

  /** A "+150" rising from the cleared bubbles. */
  public static class ScorePopup {
    public final float x, y;
    public final long  points;
    public int         age;
    ScorePopup(float x, float y, long points) {
      this.x = x; this.y = y; this.points = points;
    }
  }

  private long score      = 0;
  private long shownScore = 0;   // rolls up to the score
  private int  combo      = 0;   // clearing shots in a row
  private int  comboShown = 0;   // the combo flash being shown
  private int  streakShown = 0;  // its clearing shots in a row
  private int  comboAge   = SCORE_FX_TIME;
  /* For the end-of-game summary. */
  private int  totalPopped  = 0;
  private int  totalDropped = 0;
  private int  bestCombo    = 0;   // combo step (1 = x1 ... 5 = x3)
  private int  longestStreak = 0; // clearing shots in a row (no cap)
  private final Vector<ScorePopup> popups = new Vector<ScorePopup>();

  /** Points for one clearing shot (before the combo and difficulty). */
  static long clearPoints(int popped, int dropped) {
    return (10L * popped) + ((20L * dropped * (5 + dropped)) / 5);
  }

  /** A shot cleared bubbles: popped and dropped, at (x, y). */
  void scoreClear(int popped, int dropped, double x, double y) {
    if (localPlayer && !endOfGame) {
      com.efortin.frozenbubble.Stats.clear(popped, dropped);
    }
    if (!isArcade || endOfGame) {
      return;
    }
    combo++;
    int c = Math.min(combo, COMBO_MAX);
    totalPopped  += popped;
    totalDropped += dropped;
    bestCombo     = Math.max(bestCombo, c);
    longestStreak = Math.max(longestStreak, combo);
    if (localPlayer) {
      com.efortin.frozenbubble.Stats.best(com.efortin.frozenbubble.Stats.BEST_COMBO, c);
      com.efortin.frozenbubble.Stats.best(com.efortin.frozenbubble.Stats.LONGEST_STREAK, combo);
    }
    // x (c + 1) / 2 for the combo, x halves / 2 for the difficulty
    // (Easy x1 ... Insane x3, Ludicrous x4).
    int halves = LevelManager.scoreHalves(levelManager.getLevelIndex());
    long points = Math.round(clearPoints(popped, dropped) *
                             (c + 1) * halves / 4.0);
    score += points;
    popups.addElement(new ScorePopup((float) x + 16, (float) y, points));
    if (combo >= 2) {
      comboShown  = c;
      streakShown = combo;
      comboAge    = 0;
    }
  }

  /** A shot stuck without clearing anything: the combo ends. */
  void scoreMiss() {
    combo = 0;
  }

  private void tickScore() {
    if (shownScore < score) {
      shownScore += Math.max(1, (score - shownScore) / 4);
    }
    for (int i = popups.size() - 1; i >= 0; i--) {
      if (++popups.elementAt(i).age >= POPUP_FX_TIME) {
        popups.removeElementAt(i);
      }
    }
    if (comboAge < SCORE_FX_TIME) {
      comboAge++;
    }
    if (swapDeniedAge < SWAP_DENIED_TIME) {
      swapDeniedAge++;
    }
    if (ludicrous() && (nextBubble != null)) {
      // The frozen next bubble (34 x 42 art, 1 left and up of the
      // 32 x 32 bubble, as on a lost game), shaking after a swap try.
      boolean frozen =
          (FrozenBubble.getColorMode() == FrozenBubble.GAME_NORMAL);
      int shake = (swapDeniedAge < SWAP_SHAKE.length)
          ? SWAP_SHAKE[swapDeniedAge] : 0;
      nextBubble.absoluteMove(new android.graphics.Point(
          (frozen ? 301 : 302) + shake, frozen ? 439 : 440));
    }
  }

  public long getScore() {
    return score;
  }

  public int getTotalPopped() {
    return totalPopped;
  }

  public int getTotalDropped() {
    return totalDropped;
  }

  /** The best combo step reached (1 = x1, 2 = x1.5 ... 5 = x3). */
  public int getBestCombo() {
    return bestCombo;
  }

  /**
   * The most clearing shots in a row this game.  The multiplier stops at
   * x3 (5 in a row), but the streak keeps counting.
   */
  public int getLongestStreak() {
    return longestStreak;
  }

  public int getShots() {
    return nbBubbles;
  }

  /** The score as shown: it rolls up quickly to the real score. */
  public long getShownScore() {
    return shownScore;
  }

  public Vector<ScorePopup> getScorePopups() {
    return popups;
  }

  /** The combo flash: its multiplier step (2 = x1.5 ...), or 0. */
  public int getComboFlash() {
    return (comboAge < SCORE_FX_TIME) ? comboShown : 0;
  }

  /** The combo flash's clearing shots in a row. */
  public int getComboFlashStreak() {
    return streakShown;
  }

  public int getComboFlashAge() {
    return comboAge;
  }

  /** The bubble in flight, or <code>null</code>. */
  BubbleSprite getMovingBubble() {
    return movingBubble;
  }

  /** <code>true</code> while this player can aim the next shot. */
  boolean canAim() {
    return (movingBubble == null) && !endOfGame && !isRemote &&
           (playResult == gameEnum.PLAYING);
  }

  /**
   * Move the launched bubble.
   * @return <code>true</code> if the compressor was lowered.
   */
  public boolean manageMovingBubble() {
    boolean compressed = false;

    if (movingBubble != null) {
      movingBubble.move();
      if (movingBubble.fixed()) {
        if (!checkLost() && !isArcade) {
          /*
           * If there are no bubbles in the bubble manager, then the
           * player has won the game.  The bubble manager counts bubbles
           * that are fixed in position on the bubble grid.  Thus if
           * there are attack bubbles in motion when the bubble manager
           * is cleared, then the attack bubbles will be added to the
           * bubble manager when they stick to the bubble grid after the
           * player has already won the game.  This may need to change.
           */
          if (bubbleManager.countBubbles() == 0) {
            penguin.updateState(PenguinSprite.STATE_GAME_WON);
            if (!isArcade && (malusBar == null)) {
              puzzleWinSteps = 0;   // Puzzle: straight on to the stats
            }
            else {
              this.addSprite(new ImageSprite(new Rect(152, 190,
                                                      152 + 337,
                                                      190 + 116), gameWon));
            }
            if (highscoreManager != null) {
              highscoreManager.endLevel(nbBubbles);
            }
            playResult = gameEnum.WON;
            endOfGame = true;
            soundManager.playSound("applause", R.raw.applause);
          }
          else if (((malusBar == null) || FrozenBubble.getCompressor()) &&
                   rules().drop) {
            fixedBubbles++;
            blinkDelay = 0;

            if ((fixedBubbles == 8) && !isRemote) {
              lowerCompressor(true);
              compressed = true;
            }
          }
        }
        movingBubble = null;
      }
    }
    return compressed;
  }

  public void paint(Canvas c, double scale, int dx, int dy) {
    if (FrozenBubble.getColorMode() == FrozenBubble.GAME_NORMAL) {
      // Ludicrous: the next bubble is frozen in place (no swapping).
      nextBubble.changeImage(ludicrous() ? frozenBubbles[nextColor]
                                         : bubbles[nextColor]);
    }
    else {
      // Colourblind bubbles keep their symbols (the frozen art has none).
      nextBubble.changeImage(bubblesBlind[nextColor]);
    }
    /*
     * Arcade mode: the incoming row of bubbles starts behind the
     * compressor head and scrolls down into play, so draw it before
     * the compressor to make it slide out from underneath.
     */
    if (scrolling != null) {
      /*
       * Clip it to below the top of the compressor's solid bar; the bar
       * is drawn over it, so the bubbles emerge from underneath.
       */
      c.save();
      c.clipRect(0f, (float)(compressor.getBarTopY() * scale + dy),
                 (float)c.getWidth(), (float)c.getHeight());
      for (BubbleSprite sprite : scrolling) {
        if (sprite != null) {
          sprite.paint(c, scale, dx, dy);
        }
      }
      c.restore();
    }
    compressor.paint(c, scale, dx, dy);
    effects().paintUnder(c, scale, dx, dy);
    paintExcept(c, scale, dx, dy, scrolling);
    effects().paintOver(c, scale, dx, dy);
  }

  public void pause() {
    this.removeSprite(pausedSprite);
    this.addSprite(pausedSprite);
  }

  /** Where the pause / play button goes (x, y, width, height). */
  private Rect pauseButtonRect() {
    return new Rect((malusBar != null) ? PAUSE_BUTTON_2P_X : PAUSE_BUTTON_X,
                    PAUSE_BUTTON_Y, 32, 32);
  }

  /** Whether the "paused" panel covers the board. */
  public boolean pausePanelShown() {
    return (pausedSprite != null) && hasSprite(pausedSprite);
  }

  public void pauseButtonPressed(boolean paused) {
    if (paused) {
      if (pauseButtonSprite != null) {
        this.removeSprite(pauseButtonSprite);
      }
      if (playButtonSprite != null) {
        this.removeSprite(playButtonSprite);
        this.addSprite(playButtonSprite);
      }
    }
    else {
      if (playButtonSprite != null) {
        this.removeSprite(playButtonSprite);
      }
      if (pauseButtonSprite != null) {
        this.removeSprite(pauseButtonSprite);
        this.addSprite(pauseButtonSprite);
      }
    }
  }

  public gameEnum play(boolean key_left, boolean key_right,
                       boolean key_fire, boolean key_swap,
                       double trackball_dx,
                       boolean touch_fire, double touch_x, double touch_y,
                       boolean ats_touch_fire, double ats_touch_dx) {
    boolean ats = FrozenBubble.getAimThenShoot();
    boolean bubbleLaunched = false;
    boolean compressed = false;
    int[]   move = new int[2];
    int     attackBarBubbles = 0;
    int     currentColorWas = currentColor;
    int     nextColorWas = nextColor;
    int     numAttackBubbles = 0;

    if (malusBar != null) {
      sendToOpponent = 0;
      attackBarBubbles = malusBar.getAttackBarBubbles();
    }

    if ((ats && ats_touch_fire) || ((!ats || isRemote) && touch_fire)) {
      key_fire = true;
    }

    if (key_left && !key_right) {
      move[HORIZONTAL_MOVE] = KEY_LEFT;
    }
    else if (key_right && !key_left) {
      move[HORIZONTAL_MOVE] = KEY_RIGHT;
    }
    else {
      move[HORIZONTAL_MOVE] = 0;
    }

    if (key_fire) {
      move[FIRE] = KEY_UP;
    }
    else {
      move[FIRE] = 0;
    }

    if (key_swap) {
      if (!swapPressed) {
        swapNextLaunchBubble();
        swapPressed = true;
      }
    }
    else {
      swapPressed = false;
    }

    if (!ats && touch_fire && !isRemote && (movingBubble == null)) {
      double xx = touch_x - 318;
      double yy = 406 - touch_y;
      launchBubblePosition = (Math.PI - Math.atan2(yy, xx)) * 40.0 / Math.PI;
      clampLaunchPosition();
    }

    if ((move[FIRE] == 0) || touch_fire) {
      readyToFire = true;
    }

    /*
     * If the option to rush the player is disabled or this game
     * represents the remote player in a network game, initialize
     * hurryTime to disable automatic bubbles launches.
     */
    if (FrozenBubble.getDontRushMe() || isRemote) {
      hurryTime = 1;
    }

    if (endOfGame && (puzzleWinSteps >= 0) && (playResult == gameEnum.WON)) {
      if (++puzzleWinSteps >= PUZZLE_WIN_STEPS) {
        puzzleWinSteps = -1;
        playResult = gameEnum.NEXT_WON;
        return playResult;
      }
    }

    if (endOfGame && readyToFire && (puzzleWinSteps < 0)) {
      if (move[FIRE] == KEY_UP) {
        if (playResult == gameEnum.WON) {
          playResult = gameEnum.NEXT_WON;
        }
        else {
          playResult = gameEnum.NEXT_LOST;
        }
        return playResult;
      }
      else {
        penguin.updateState(PenguinSprite.STATE_VOID);

        /*
         * If the game is over because of bubble overflow, wait until
         * all the bubbles have stopped moving to freeze them.
         */
        if (frozenify && (goingUp.size() == 0) && (movingBubble == null)) {
          frozenify();
        }
      }
    }
    else {
      if ((move[FIRE] == KEY_UP) || (hurryTime > HURRY_ME_TIME)) {
        if (getOkToFire()) {
          nbBubbles++;
          if (localPlayer) {
            com.efortin.frozenbubble.Stats.add(com.efortin.frozenbubble.Stats.SHOTS, 1);
          }
          movingBubble = new BubbleSprite(new Rect(302, 390, 32, 32),
                                          launchBubblePosition,
                                          currentColor,
                                          bubbles[currentColor],
                                          bubblesBlind[currentColor],
                                          frozenBubbles[currentColor],
                                          targetedBubbles, bubbleBlink,
                                          bubbleManager, soundManager, this);
          this.addSprite(movingBubble);
          bubbleLaunched = true;
          currentColor = nextColor;

          if (isRemote) {
            nextColor = newNextColor;
          }
          else {
            nextColor = bubbleManager.nextBubbleIndex(random);
          }

          if (FrozenBubble.getColorMode() == FrozenBubble.GAME_NORMAL) {
            nextBubble.changeImage(bubbles[nextColor]);
          }
          else {
            nextBubble.changeImage(bubblesBlind[nextColor]);
          }

          launchBubble.changeColor(currentColor);
          penguin.updateState(PenguinSprite.STATE_FIRE);
          soundManager.playSound("launch", R.raw.launch);
          readyToFire = false;
          hurryTime = 0;

          if (malusBar != null) {
            malusBar.releaseTime = RELEASE_TIME;
          }

          removeSprite(hurrySprite);
        }
        else {
          penguin.updateState(PenguinSprite.STATE_VOID);
        }
      }
      else {
        double dx = 0;
        if (move[HORIZONTAL_MOVE] == KEY_LEFT) {
          dx -= LAUNCH_DIRECTION_STEP;
        }
        if (move[HORIZONTAL_MOVE] == KEY_RIGHT) {
          dx += LAUNCH_DIRECTION_STEP;
        }
        dx += trackball_dx;
        if (ats) {
          dx += ats_touch_dx;
        }
        launchBubblePosition += dx;
        clampLaunchPosition();
        launchBubble.changeDirection(launchBubblePosition);
        updatePenguinState(dx);
      }
    }

    /*
     * The moving bubble is moved twice, which produces smoother
     * animation. Thus the moving bubble effectively moves at twice the
     * animation speed with respect to other bubbles that are only
     * moved once per iteration.
     */
    compressed  = manageMovingBubble();
    compressed |= manageMovingBubble();

    if ((movingBubble == null) && !endOfGame) {
      hurryTime++;
      if (malusBar != null)
        malusBar.releaseTime++;
      /*
       * If hurryTime == 2 (1 + 1) we could be in the "Don't rush me"
       * mode.  Remove the sprite just in case the user switched
       * to this mode when the "Hurry" sprite was shown, to make it
       * disappear.
       */
      if (hurryTime == 2) {
        removeSprite(hurrySprite);
      }
      if (hurryTime >= 240) {
        if (hurryTime%40 == 10) {
          addSprite(hurrySprite);
          soundManager.playSound("hurry", R.raw.hurry);
        }
        else if (hurryTime%40 == 35) {
          removeSprite(hurrySprite);
        }
      }
      if (malusBar != null) {
        if (getOkToFire() && (attackBarBubbles > 0) &&
            ((malusBar.releaseTime > RELEASE_TIME) || isRemote)) {
          numAttackBubbles = releaseBubbles();
          malusBar.releaseTime = 0;
        }
      }
    }

    if (!isArcade && ((malusBar == null) || FrozenBubble.getCompressor()) &&
        rules().drop) {
      if (fixedBubbles == 6) {
        if (blinkDelay < 15) {
          blinkLine(blinkDelay);
        }
        blinkDelay++;
        if (blinkDelay == 40) {
          blinkDelay = 0;
        }
      }
      else if (fixedBubbles == 7) {
        if (blinkDelay < 15) {
          blinkLine(blinkDelay);
        }
        blinkDelay++;
        if (blinkDelay == 25) {
          blinkDelay = 0;
        }
      }
    }

    if (!endOfGame && isArcade) {
      scrollBubbles();
    }

    for (int i = 0; i < falling.size(); i++) {
      ((BubbleSprite)falling.elementAt(i)).fall();
    }

    for (int i = 0; i < goingUp.size(); i++) {
      ((BubbleSprite)goingUp.elementAt(i)).goUp();
    }

    for (int i = 0; i < jumping.size(); i++) {
      ((BubbleSprite)jumping.elementAt(i)).jump();
    }

    /*
     * Perform game synchronization tasks.
     */
    if (!endOfGame && movingBubble == null) {
      synchronizeBubbleManager();
    }

    /*
     * In an arcade or multiplayer game, check if the player lost due to
     * scrolling or attack bubbles overflowing the play area.
     */
    if ((malusBar != null) || isArcade) {
      checkLost();
    }

    /*
     * If this player is the local player and is participating in a
     * network game, transmit the local player action to the remote
     * player if an action occurred.
     */
    if ((networkManager != null) && (malusBar != null)) {
      if (bubbleLaunched || compressed || swapPressed ||
          (numAttackBubbles > 0)) {
        if (bubbleLaunched || (numAttackBubbles > 0)) {
          gridChecksum = 0;
        }
        if (!isRemote) {
          networkManager.sendLocalPlayerAction(player,
                                               compressed,
                                               bubbleLaunched,
                                               swapPressed,
                                               0,
                                               currentColorWas,
                                               nextColorWas,
                                               nextColor,
                                               attackBarBubbles,
                                               malusBar.attackBubbles,
                                               launchBubblePosition);
        }
      }
      else if ((gridChecksum == 0) && getOkToFire()) {
        calculateGridChecksum();
      }
    }

    if (malusBar != null) {
      malusBar.clearAttackBubbles();
    }

    return gameEnum.PLAYING;
  }

  /**
   * Populate random columns in a row of attack bubbles to launch onto
   * the game field.
   * <p>In an actual play field, the rows alternate between a maximum 7
   * and 8 bubbles per row.  Thus 7 bubbles are sent up as that is the
   * maximum number of bubbles that can fit in each alternating row.
   * <p>There are 15 distinct positions ("lanes") for bubbles to occupy
   * between two consecutive rows.  Thus we send up a maximum 7 bubbles
   * in randomly selected "lanes" from the 15 available.
   * @return The number of attack bubbles launched.
   */
  private int releaseBubbles() {
    if (malusBar == null) {
      return 0;
    }

    int numBubblesLaunched = 0;

    /*
     * If this game represents a remote player, the the attack bubbles
     * are calculated on the remote machine and sent over the network.
     * Simply use the supplied attack bubble buffer to initiate attack
     * bubble launches. 
     */
    if (isRemote) {
      for (int i = 0; i < LevelManager.LANES; i++) {
        if (malusBar.attackBubbles[i] >= 0) {
          numBubblesLaunched++;
          int color = malusBar.attackBubbles[i];
          BubbleSprite malusBubble = new BubbleSprite(
            new Rect(columnX[i], 44+(LevelManager.MAX_ROWS*28), 32, 32),
            START_LAUNCH_DIRECTION,
            color, bubbles[color], bubblesBlind[color],
            frozenBubbles[color], targetedBubbles, bubbleBlink,
            bubbleManager, soundManager, this);
          goingUp.add(malusBubble);
          this.addSprite(malusBubble);
        }
      }
      malusBar.removeAttackBubbles(numBubblesLaunched);
    }
    else if (malusBar.getAttackBarBubbles() > 0) {
      boolean[] lanes = new boolean[LevelManager.LANES];
      int malusBalls = malusBar.removeLine();
      int pos;

      while (malusBalls > 0) {
        pos = random.nextInt(LevelManager.LANES);
        if (!lanes[pos]) {
          lanes[pos] = true;
          malusBalls--;
        }
      }

      for (int i = 0; i < LevelManager.LANES; i++) {
        if (lanes[i]) {
          numBubblesLaunched++;
          int color = random.nextInt(
              LevelManager.colours(FrozenBubble.getDifficulty()));
          malusBar.setAttackBubble(i, color);
          BubbleSprite malusBubble = new BubbleSprite(
            new Rect(columnX[i], 44+(LevelManager.MAX_ROWS*28), 32, 32),
            START_LAUNCH_DIRECTION,
            color, bubbles[color], bubblesBlind[color],
            frozenBubbles[color], targetedBubbles, bubbleBlink,
            bubbleManager, soundManager, this);
          goingUp.add(malusBubble);
          this.addSprite(malusBubble);
        }
      }
    }

    return numBubblesLaunched;
  }

  private Sprite restoreSprite(Bundle map, Vector<BmpWrap> imageList, int i) {
    int left = map.getInt(String.format("%d-%d-left", player, i));
    int right = map.getInt(String.format("%d-%d-right", player, i));
    int top = map.getInt(String.format("%d-%d-top", player, i));
    int bottom = map.getInt(String.format("%d-%d-bottom", player, i));
    int type = map.getInt(String.format("%d-%d-type", player, i));
    if (type == Sprite.TYPE_BUBBLE) {
      int color = map.getInt(String.format("%d-%d-color", player, i));
      double moveX = map.getDouble(String.format("%d-%d-moveX", player, i));
      double moveY = map.getDouble(String.format("%d-%d-moveY", player, i));
      double realX = map.getDouble(String.format("%d-%d-realX", player, i));
      double realY = map.getDouble(String.format("%d-%d-realY", player, i));
      boolean fixed = map.getBoolean(String.format("%d-%d-fixed", player, i));
      boolean blink = map.getBoolean(String.format("%d-%d-blink", player, i));
      boolean released =
          map.getBoolean(String.format("%d-%d-released", player, i));
      boolean checkJump =
          map.getBoolean(String.format("%d-%d-checkJump", player, i));
      boolean checkFall =
          map.getBoolean(String.format("%d-%d-checkFall", player, i));
      int fixedAnim = map.getInt(String.format("%d-%d-fixedAnim", player, i));
      boolean frozen =
          map.getBoolean(String.format("%d-%d-frozen", player, i));
      Point lastOpenPosition = new Point(
          map.getInt(String.format("%d-%d-lastOpenPosition.x", player, i)),
          map.getInt(String.format("%d-%d-lastOpenPosition.y", player, i)));
      int scroll = map.getInt(String.format("%d-%d-scroll", player, i));
      int scrollMax = map.getInt(String.format("%d-%d-scrollMax", player, i));
      return new BubbleSprite(new Rect(left, top, right, bottom),
                              color, moveX, moveY, realX, realY,
                              fixed, blink, released, checkJump, checkFall,
                              fixedAnim, scroll, scrollMax,
                              (frozen ? frozenBubbles[color] : bubbles[color]),
                              lastOpenPosition,
                              bubblesBlind[color],
                              frozenBubbles[color],
                              targetedBubbles, bubbleBlink,
                              bubbleManager, soundManager, this);
    }
    else if (type == Sprite.TYPE_IMAGE) {
      int imageId = map.getInt(String.format("%d-%d-imageId", player, i));
      return new ImageSprite(new Rect(left, top, right, bottom),
                             (BmpWrap)imageList.elementAt(imageId));
    }
    else if (type == Sprite.TYPE_LAUNCH_BUBBLE) {
      int currentColor =
          map.getInt(String.format("%d-%d-currentColor", player, i));
      double currentDirection =
        map.getDouble(String.format("%d-%d-currentDirection", player, i));
      return new LaunchBubbleSprite(currentColor, currentDirection,
                                    launcher, bubbles, bubblesBlind);
    }
    else if (type == Sprite.TYPE_PENGUIN) {
      int currentPenguin =
          map.getInt(String.format("%d-%d-currentPenguin", player, i));
      int count = map.getInt(String.format("%d-%d-count", player, i));
      int finalState =
          map.getInt(String.format("%d-%d-finalState", player, i));
      int nextPosition =
          map.getInt(String.format("%d-%d-nextPosition", player, i));

      return new PenguinSprite(getPenguinRect(player), penguins, random,
                               currentPenguin, count, finalState,
                               nextPosition);
    }
    else {
      Log.e("frozen-bubble", "Unrecognized sprite type: " + type);
      return null;
    }
  }

  public void restoreState(Bundle map, Vector<BmpWrap> imageList) {
    Vector<Sprite> savedSprites = new Vector<Sprite>();
    int numSavedSprites =
        map.getInt(String.format("%d-numSavedSprites", player));
    for (int i = 0; i < numSavedSprites; i++) {
      savedSprites.addElement(restoreSprite(map, imageList, i));
    }

    restoreSprites(map, savedSprites, player);

    if (jumping == null) {
      jumping = new Vector<Sprite>();
    }
    int numJumpingSprites =
        map.getInt(String.format("%d-numJumpingSprites", player));
    for (int i = 0; i < numJumpingSprites; i++) {
      int spriteIdx = map.getInt(String.format("%d-jumping-%d", player, i));
      jumping.addElement(savedSprites.elementAt(spriteIdx));
    }
    if (goingUp == null) {
      goingUp = new Vector<Sprite>();
    }
    int numGoingUpSprites =
        map.getInt(String.format("%d-numGoingUpSprites", player));
    for (int i = 0; i < numGoingUpSprites; i++) {
      int spriteIdx = map.getInt(String.format("%d-goingUp-%d", player, i));
      goingUp.addElement(savedSprites.elementAt(spriteIdx));
    }
    if (falling == null) {
      falling = new Vector<Sprite>();
    }
    int numFallingSprites =
        map.getInt(String.format("%d-numFallingSprites", player));
    for (int i = 0; i < numFallingSprites; i++) {
      int spriteIdx = map.getInt(String.format("%d-falling-%d", player, i));
      falling.addElement(savedSprites.elementAt(spriteIdx));
    }
    if (bubblePlay == null) {
      bubblePlay = new BubbleSprite[LevelManager.NUM_COLS]
                                   [LevelManager.NUM_ROWS];
    }
    for (int i = 0; i < LevelManager.NUM_COLS; i++) {
      for (int j = 0; j < LevelManager.NUM_ROWS; j++) {
        int spriteIdx =
            map.getInt(String.format("%d-play-%d-%d", player, i, j));
        if (spriteIdx != -1) {
          bubblePlay[i][j] = (BubbleSprite)savedSprites.elementAt(spriteIdx);
        }
        else {
          bubblePlay[i][j] = null;
        }
      }
    }
    if (isArcade) {
      if (scrolling == null) {
        scrolling = new BubbleSprite[LevelManager.NUM_COLS];
      }
      for (int i = 0; i < LevelManager.NUM_COLS; i++) {
        int spriteIdx =
            map.getInt(String.format("%d-scrolling-%d", player, i));
        if (spriteIdx != -1) {
          scrolling[i] = (BubbleSprite)savedSprites.elementAt(spriteIdx);
          scrolling[i].setIced(true);
        }
        else {
          scrolling[i] = null;
        }
      }
    }
    int launchBubbleId =
        map.getInt(String.format("%d-launchBubbleId", player));
    launchBubble = (LaunchBubbleSprite)savedSprites.elementAt(launchBubbleId);
    launchBubblePosition =
        map.getDouble(String.format("%d-launchBubblePosition", player));
    if (malusBar != null) {
      malusBar.restoreState(map, player);
      this.addSprite(malusBar);
    }
    int penguinId = map.getInt(String.format("%d-penguinId", player));
    penguin       = (PenguinSprite)savedSprites.elementAt(penguinId);
    compressor.restoreState(map, player);
    int nextBubbleId = map.getInt(String.format("%d-nextBubbleId", player));
    nextBubble       = (ImageSprite)savedSprites.elementAt(nextBubbleId);
    currentColor     = map.getInt(String.format("%d-currentColor", player));
    nextColor        = map.getInt(String.format("%d-nextColor", player));
    int movingBubbleId =
        map.getInt(String.format("%d-movingBubbleId", player));
    if (movingBubbleId == -1) {
      movingBubble = null;
    }
    else {
      movingBubble = (BubbleSprite)savedSprites.elementAt(movingBubbleId);
    }
    bubbleManager.restoreState(map, player);
    int pauseButtonId =
        map.getInt(String.format("%d-pauseButtonId", player));
    // Sprite ids start at 0 (the pause button is usually sprite 0).
    if (pauseButtonId < 0) {
      pauseButtonSprite = null;
    }
    else {
      pauseButtonSprite = (ImageSprite) savedSprites.elementAt(pauseButtonId);
      // Games saved before the button moved: put it in its new place.
      pauseButtonSprite.changeSpriteArea(pauseButtonRect());
    }
    int playButtonId =
        map.getInt(String.format("%d-playButtonId", player));
    if (playButtonId < 0) {
      playButtonSprite = null;
    }
    else {
      playButtonSprite = (ImageSprite) savedSprites.elementAt(playButtonId);
      playButtonSprite.changeSpriteArea(pauseButtonRect());
    }
    fixedBubbles   = map.getInt(String.format("%d-fixedBubbles", player));
    nbBubbles      = map.getInt(String.format("%d-nbBubbles", player));
    score          = map.getLong(String.format("%d-score", player), 0);
    shownScore     = score;
    combo          = map.getInt(String.format("%d-combo", player), 0);
    totalPopped    = map.getInt(String.format("%d-totalPopped", player), 0);
    totalDropped   = map.getInt(String.format("%d-totalDropped", player), 0);
    bestCombo      = map.getInt(String.format("%d-bestCombo", player), 0);
    longestStreak  = map.getInt(String.format("%d-longestStreak", player), 0);
    sendToOpponent = map.getInt(String.format("%d-sendToOpponent", player));
    blinkDelay     = map.getInt(String.format("%d-blinkDelay", player));
    int hurryId    = map.getInt(String.format("%d-hurryId", player));
    hurrySprite    = (ImageSprite)savedSprites.elementAt(hurryId);
    hurryTime      = map.getInt(String.format("%d-hurryTime", player));
    int pausedId   = map.getInt(String.format("%d-pausedId", player));
    pausedSprite   = (ImageSprite)savedSprites.elementAt(pausedId);
    // Saves from before the panel moved back to the center.
    pausedSprite.changeSpriteArea(new Rect(152, PAUSED_PANEL_Y, 337, 116));
    readyToFire    = map.getBoolean(String.format("%d-readyToFire", player));
    endOfGame      = map.getBoolean(String.format("%d-endOfGame", player));
    frozenify      = map.getBoolean(String.format("%d-frozenify", player));
    frozenifyX     = map.getInt(String.format("%d-frozenifyX", player));
    frozenifyY     = map.getInt(String.format("%d-frozenifyY", player));
  }

  public void resume() {
    this.removeSprite(pausedSprite);
  }

  public void saveState(Bundle map) {
    /*
     * Leave popped (jumping) and dropped (falling) bubbles out of the
     * save.  They have already left the grid and been scored, and a
     * continued game should open on a clean board rather than with
     * bubbles frozen mid-animation.  The live game keeps them.
     */
    Vector<Sprite> leaving = new Vector<Sprite>(jumping);
    leaving.addAll(falling);
    Vector<Sprite> jumpingWas = jumping;
    Vector<Sprite> fallingWas = falling;
    for (Sprite sprite : leaving) {
      removeSprite(sprite);
    }
    jumping = new Vector<Sprite>();
    falling = new Vector<Sprite>();
    try {
      saveSnapshot(map);
    } finally {
      jumping = jumpingWas;
      falling = fallingWas;
      for (Sprite sprite : leaving) {
        addSprite(sprite);
      }
    }
  }

  private void saveSnapshot(Bundle map) {
    Vector<Sprite> savedSprites = new Vector<Sprite>();

    saveSprites(map, savedSprites, player);

    for (int i = 0; i < jumping.size(); i++) {
      ((Sprite)jumping.elementAt(i)).saveState(map, savedSprites, player);
      map.putInt(String.format("%d-jumping-%d", player, i),
                 ((Sprite)jumping.elementAt(i)).getSavedId());
    }
    map.putInt(String.format("%d-numJumpingSprites", player), jumping.size());
    for (int i = 0; i < goingUp.size(); i++) {
      ((Sprite)goingUp.elementAt(i)).saveState(map, savedSprites, player);
      map.putInt(String.format("%d-goingUp-%d", player, i),
                 ((Sprite)goingUp.elementAt(i)).getSavedId());
    }
    map.putInt(String.format("%d-numGoingUpSprites", player), goingUp.size());
    for (int i = 0; i < falling.size(); i++) {
      ((Sprite)falling.elementAt(i)).saveState(map, savedSprites, player);
      map.putInt(String.format("%d-falling-%d", player, i),
                 ((Sprite)falling.elementAt(i)).getSavedId());
    }
    map.putInt(String.format("%d-numFallingSprites", player), falling.size());
    for (int i = 0; i < LevelManager.NUM_COLS; i++) {
      for (int j = 0; j < LevelManager.NUM_ROWS; j++) {
        if (bubblePlay[i][j] != null) {
          bubblePlay[i][j].saveState(map, savedSprites, player);
          map.putInt(String.format("%d-play-%d-%d", player, i, j),
                     bubblePlay[i][j].getSavedId());
        }
        else {
          map.putInt(String.format("%d-play-%d-%d", player, i, j), -1);
        }
      }
    }
    if (isArcade) {
      for (int i = 0; i < LevelManager.NUM_COLS; i++) {
        if (scrolling[i] != null) {
          scrolling[i].saveState(map, savedSprites, player);
          map.putInt(String.format("%d-scrolling-%d", player, i),
                     scrolling[i].getSavedId());
        }
        else {
          map.putInt(String.format("%d-scrolling-%d", player, i), -1);
        }
      }
    }
    launchBubble.saveState(map, savedSprites, player);
    map.putInt(String.format("%d-launchBubbleId", player),
               launchBubble.getSavedId());
    map.putDouble(String.format("%d-launchBubblePosition", player),
                  launchBubblePosition);
    if (malusBar != null) {
      malusBar.saveState(map, player);
    }
    penguin.saveState(map, savedSprites, player);
    compressor.saveState(map, player);
    map.putInt(String.format("%d-penguinId", player), penguin.getSavedId());
    nextBubble.saveState(map, savedSprites, player);
    map.putInt(String.format("%d-nextBubbleId", player),
               nextBubble.getSavedId());
    map.putInt(String.format("%d-currentColor", player), currentColor);
    map.putInt(String.format("%d-nextColor", player), nextColor);
    if (movingBubble != null) {
      movingBubble.saveState(map, savedSprites, player);
      map.putInt(String.format("%d-movingBubbleId", player),
                 movingBubble.getSavedId());
    }
    else {
      map.putInt(String.format("%d-movingBubbleId", player), -1);
    }
    bubbleManager.saveState(map, player);
    if (pauseButtonSprite != null) {
      pauseButtonSprite.saveState(map, savedSprites, player);
      map.putInt(String.format("%d-pauseButtonId", player),
                 pauseButtonSprite.getSavedId());
    }
    else {
      map.putInt(String.format("%d-pauseButtonId", player), -1);
    }
    if (playButtonSprite != null) {
      playButtonSprite.saveState(map, savedSprites, player);
      map.putInt(String.format("%d-playButtonId", player),
                 playButtonSprite.getSavedId());
    }
    else {
      map.putInt(String.format("%d-playButtonId", player), -1);
    }
    map.putInt(String.format("%d-fixedBubbles", player), fixedBubbles);
    map.putInt(String.format("%d-nbBubbles", player), nbBubbles);
    map.putLong(String.format("%d-score", player), score);
    map.putInt(String.format("%d-combo", player), combo);
    map.putInt(String.format("%d-totalPopped", player), totalPopped);
    map.putInt(String.format("%d-totalDropped", player), totalDropped);
    map.putInt(String.format("%d-bestCombo", player), bestCombo);
    map.putInt(String.format("%d-longestStreak", player), longestStreak);
    map.putInt(String.format("%d-sendToOpponent", player), sendToOpponent);
    map.putInt(String.format("%d-blinkDelay", player), blinkDelay);
    hurrySprite.saveState(map, savedSprites, player);
    map.putInt(String.format("%d-hurryId", player), hurrySprite.getSavedId());
    map.putInt(String.format("%d-hurryTime", player), hurryTime);
    pausedSprite.saveState(map, savedSprites, player);
    map.putInt(String.format("%d-pausedId", player), pausedSprite.getSavedId());
    map.putBoolean(String.format("%d-readyToFire", player), readyToFire);
    map.putBoolean(String.format("%d-endOfGame", player), endOfGame);
    map.putBoolean(String.format("%d-frozenify", player), frozenify);
    map.putInt(String.format("%d-frozenifyX", player), frozenifyX);
    map.putInt(String.format("%d-frozenifyY", player), frozenifyY);
    map.putInt(String.format("%d-numSavedSprites", player),
               savedSprites.size());
    for (int i = 0; i < savedSprites.size(); i++) {
      ((Sprite)savedSprites.elementAt(i)).clearSavedId();
    }
  }

  void scrollBubbles() {
    boolean scroll = compressor.checkScroll();
    int moveDown = (int) compressor.getMoveDown();
    if (scroll) {
      for (int row = LevelManager.NUM_ROWS - 1; row >= 0; row--) {
        for (int column = 0; column < LevelManager.NUM_COLS; column++) {
          if (bubblePlay[column][row] != null) {
            bubblePlay[column][row].scroll(moveDown);
          }
        }
      }
      for (int column = 0; column < LevelManager.NUM_COLS; column++) {
        if (scrolling[column] != null) {
          scrolling[column].scroll(moveDown);
        }
      }
    }
    if ((movingBubble == null) && (moveDown >= 28.)) {
      compressor.moveDownSubtract(28.);
      for (int row = LevelManager.NUM_ROWS - 1; row > 0; row--) {
        for (int column = 0; column < LevelManager.NUM_COLS; column++) {
          bubblePlay[column][row    ] = bubblePlay[column][row - 1];
          bubblePlay[column][row - 1] = null;
        }
      }
      for (int column = 0; column < LevelManager.NUM_COLS; column++) {
        bubblePlay[column][0] = scrolling[column];
        if (scrolling[column] != null) {
          // In play now: melt the ice, as a quick wave from the left.
          scrolling[column].melt(column);
        }
      }
      addScrollRow();
    }
  }

  /**
   * Set the game result associated with this player.
   * @param result - GAME_WON if this player won the game, GAME_LOST if
   * this player lost the game.
   */
  public void setGameResult(gameEnum result) {
    if (!endOfGame) {
      playResult = result;
      if (result == gameEnum.WON)
      {
        penguin.updateState(PenguinSprite.STATE_GAME_WON);
        this.addSprite(new ImageSprite(new Rect(152, 190,
                                                152 + 337,
                                                190 + 116), gameWon));
      }
      else if (result == gameEnum.LOST)
      {
        penguin.updateState(PenguinSprite.STATE_GAME_LOST);
        this.addSprite(new ImageSprite(new Rect(152, 190,
                                                152 + 337,
                                                190 + 116), gameLost));
      }
      endOfGame = true;
    }
  }

  /**
   * Perform bubble grid and compressor synchronization.
   * <p>To prevent the appearance of glitches, the game field should not
   * be synchronized while bubbles are in motion.
   * @param newGrid - the new bubble grid to apply to the game field.
   * @param newSteps - the number of compressor steps to lower to.
   */
  public void setGrid(byte[][] newGrid, byte newSteps) {
    if (newGrid != null) {
      compressor.init();
      falling.clear();
      goingUp.clear();
      jumping.clear();
      bubbleManager.initialize();
      removeAllBubbleSprites();
      for (int i = 0; i < LevelManager.NUM_COLS; i++) {
        for (int j = 0; j < LevelManager.NUM_ROWS; j++) {
          bubblePlay[i][j] = null;
          if (newGrid[i][j] != -1) {
            bubblePlay[i][j] = new BubbleSprite(
                new Rect(190+i*32-(j%2)*16, 44+j*28, 32, 32),
                newGrid[i][j],
                bubbles[newGrid[i][j]], bubblesBlind[newGrid[i][j]],
                frozenBubbles[newGrid[i][j]], bubbleBlink, bubbleManager,
                soundManager, this);
            this.addSprite(bubblePlay[i][j]);
          }
        }
      }
    }
    for (int index = 0; index < newSteps; index++) {
      lowerCompressor(false);
    }
  }

  public void setLaunchBubbleColors(int current, int next, int newNext) {
    currentColor = current;
    nextColor    = next;
    newNextColor = newNext;
    launchBubble.changeColor(currentColor);

    if (FrozenBubble.getColorMode() == FrozenBubble.GAME_NORMAL)
      nextBubble.changeImage(bubbles[nextColor]);
    else
      nextBubble.changeImage(bubblesBlind[nextColor]);
  }

  public void setPosition(double value) {
    if (!endOfGame) {
      double dx = value - launchBubblePosition;
      /*
       * For small position changes, don't update the penguin state.
       */
      if ((dx <  LAUNCH_DIRECTION_MIN_STEP) &&
          (dx > -LAUNCH_DIRECTION_MIN_STEP))
        dx = 0;
      launchBubblePosition = value;
      clampLaunchPosition();
      launchBubble.changeDirection(launchBubblePosition);
      updatePenguinState(dx);
    }
  }

  public void swapNextLaunchBubble() {
    if (ludicrous()) {
      // No swapping at Ludicrous (button, sign tap and key alike): the
      // frozen next bubble shakes and cracks, with an icy clink.
      if (swapDeniedAge >= SWAP_SHAKE.length) {
        soundManager.playSound("rebound", R.raw.rebound);
      }
      swapDeniedAge = 0;
      return;
    }
    if (currentColor != nextColor) {
      int tempColor = currentColor;
      currentColor  = nextColor;
      nextColor     = tempColor;
      launchBubble.changeColor(currentColor);

      if (FrozenBubble.getColorMode() == FrozenBubble.GAME_NORMAL)
        nextBubble.changeImage(bubbles[nextColor]);
      else
        nextBubble.changeImage(bubblesBlind[nextColor]);

      soundManager.playSound("whip", R.raw.whip);
    }
  }

  /**
   * This function is an unfortunate patch that is necessitated due to
   * the fact that there is as of yet an unfixed bug in the BubbleSprite
   * management code.
   * <p>Somewhere amongst goUp() and move() in BubbleSprite.java, a flaw
   * exists whereby a bubble is added to the bubble manager, and the
   * bubble sprite is added to the game screen, but the entry in the
   * bubblePlay grid was either rendered null or a bubble superposition
   * in the grid occurred.  The former is suspected, because ensuring
   * the grid location is null before assigning a bubble sprite to it is
   * very rigorously enforced.
   * <p><b>TODO</b> - fix the grid entry bug.
   */
  public void synchronizeBubbleManager() {
    int numBubblesManager = bubbleManager.countBubbles();
    int numBubblesPlay = 0;
    /*
     * Check the bubble sprite grid for occupied locations.
     */
    for (int i = 0; i < LevelManager.NUM_COLS; i++) {
      for (int j = 0; j < LevelManager.NUM_ROWS; j++) {
        if (bubblePlay[i][j] != null ) {
          numBubblesPlay++;
        }
      }
    }
    if (isArcade) {
      for (int i = 0; i < LevelManager.NUM_COLS; i++) {
        if (scrolling[i] != null) {
          numBubblesPlay++;
        }
      }
    }
    /*
     * If the number of bubble sprite grid entries does not match the
     * number of bubbles in the bubble manager, then we need to re-
     * initialize the bubble manager, and re-initialize all the bubble
     * sprites on the game screen.  You would be unable to win prior to
     * the addition of this synchronization code due to the number of
     * bubbles in the bubble manager never reaching zero, and the excess
     * sprite or sprites would remain stuck on the screen.
     */
    if (numBubblesManager != numBubblesPlay) {
      bubbleManager.initialize();
      removeAllBubbleSprites();
      for (int i = 0; i < LevelManager.NUM_COLS; i++) {
        for (int j = 0; j < LevelManager.NUM_ROWS; j++) {
          if (bubblePlay[i][j] != null ) {
            bubblePlay[i][j].addToManager();
            this.addSprite(bubblePlay[i][j]);
          }
        }
      }
      if (isArcade) {
        for (int i = 0; i < LevelManager.NUM_COLS; i++) {
          if (scrolling[i] != null) {
            scrolling[i].addToManager();
            this.addSprite(scrolling[i]);
          }
        }
      }
      for (int i = 0; i < falling.size(); i++) {
        this.addSprite(falling.elementAt(i));
      }
      for (int i = 0; i < goingUp.size(); i++) {
        this.addSprite(goingUp.elementAt(i));
      }
      for (int i = 0; i < jumping.size(); i++) {
        this.addSprite(jumping.elementAt(i));
      }
    }
  }

  public void updatePenguinState(double dx) {
    if (dx < 0) {
      penguin.updateState(PenguinSprite.STATE_TURN_LEFT);
    }
    else if (dx > 0) {
      penguin.updateState(PenguinSprite.STATE_TURN_RIGHT);
    }
    else {
      penguin.updateState(PenguinSprite.STATE_VOID);
    }
  }
}
