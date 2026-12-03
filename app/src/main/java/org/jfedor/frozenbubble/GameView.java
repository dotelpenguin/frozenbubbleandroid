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

/* This file is derived from the LunarView.java file which is part of
 * the Lunar Lander game included with Android documentation.  The
 * copyright notice for the Lunar Lander is reproduced below.
 */

/*
 * Copyright (c) 2007 Google Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or
 * implied.  See the License for the specific language governing
 * permissions and limitations under the License.
 *
 */

package org.jfedor.frozenbubble;

import com.efortin.frozenbubble.Prefs;
import com.efortin.frozenbubble.Stats;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Vector;

import org.gsanson.frozenbubble.MalusBar;
import org.jfedor.frozenbubble.GameScreen.eventEnum;
import org.jfedor.frozenbubble.GameScreen.gameEnum;
import org.jfedor.frozenbubble.GameScreen.stateEnum;
import org.jfedor.frozenbubble.GameView.NetGameInterface.NetworkStatus;
import org.jfedor.frozenbubble.GameView.NetGameInterface.RemoteInterface;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import com.efortin.frozenbubble.ComputerAI;
import com.efortin.frozenbubble.HighscoreDO;
import com.efortin.frozenbubble.HighscoreManager;
import com.efortin.frozenbubble.NetworkManager;
import com.efortin.frozenbubble.NetworkManager.GameFieldData;
import com.efortin.frozenbubble.NetworkManager.PlayerAction;
import com.efortin.frozenbubble.NetworkManager.connectEnum;
import com.efortin.frozenbubble.VirtualInput;

public class GameView extends SurfaceView
  implements SurfaceHolder.Callback {

  public static final int  GAMEFIELD_WIDTH          = 320;
  public static final int  GAMEFIELD_HEIGHT         = 480;
  public static final int  EXTENDED_GAMEFIELD_WIDTH = 640;

  private boolean         levelStarted   = false;
  private boolean         muteKeyToggle  = false;
  private boolean         pauseKeyToggle = false;
  private int             gameLocale;
  private int             numPlayers;
  private int             numPlayer1GamesWon;
  private int             numPlayer2GamesWon;
  private ComputerAI      mOpponent;
  private Context         mContext;
  private gameEnum        game1Status;
  private GameThread      mGameThread;
  private NetworkManager  mNetworkManager;
  private Object          input1Lock;
  private Object          input2Lock;
  private PlayerInput     mPlayer1;
  private PlayerInput     mPlayer2;
  private RemoteInterface remoteInterface;
  private VirtualInput    mLocalInput;
  private VirtualInput    mRemoteInput;

  //********************************************************************
  // Listener interface for various events
  //********************************************************************

  /**
   * Game event listener user set.
   * @author Eric Fortin
   *
   */
  public interface GameListener {
    public abstract void onGameEvent(eventEnum event);
  }

  GameListener mGameListener;

  public void setGameListener(GameListener gl) {
    mGameListener = gl;
  }

  /**
   * Network game interface.  This interface declares methods that must
   * be implemented by the network management class to implement a
   * distributed network multiplayer game.
   * @author Eric Fortin
   *
   */
  public interface NetGameInterface {
    /**
     * A class to encapsulate all network status variables used in
     * drawing the network status screen.
     * @author efortin
     *
     */
    public class NetworkStatus {
      public int     localPlayerId;
      public int     remotePlayerId;
      public boolean isConnected;
      public boolean playerJoined;
      public boolean gotFieldData;
      public boolean gotPrefsData;
      public boolean readyToPlay;
      public String  localIpAddress;
      public String  remoteIpAddress;
      /** The other phone has sent its status (and version, if any). */
      public boolean versionKnown;
      /** It runs this same version: only then can the game start. */
      public boolean versionsMatch;
      /** Its version name ("1.6"), or null: an older version. */
      public String  remoteVersion;

      public NetworkStatus() {
        isConnected     = false;
        playerJoined    = false;
        gotFieldData    = false;
        gotPrefsData    = false;
        readyToPlay     = false;
        localIpAddress  = null;
        remoteIpAddress = null;
      }
    };

    /**
     * This class encapsulates player action and game field storage for
     * use by the game thread to determine when to process remote player
     * actions and game field bubble grid synchronization tasks.
     * @author Eric Fortin
     *
     */
    public class RemoteInterface {
      public boolean       gotAction;
      public boolean       gotFieldData;
      public boolean       gotPrefsData;
      public PlayerAction  playerAction;
      public GameFieldData gameFieldData;

      public RemoteInterface(PlayerAction action, GameFieldData fieldData) {
        gotAction     = false;
        gotFieldData  = false;
        gotPrefsData  = false;
        playerAction  = action;
        gameFieldData = fieldData;
      }

      public void cleanUp() {
        gotAction     = false;
        gotFieldData  = false;
        gotPrefsData  = false;
        playerAction  = null;
        gameFieldData = null;
      }
    };

    /*
     * Force the implementer to supply the following methods.
     */
    public abstract void checkRemoteChecksum();
    public abstract void cleanUp();
    public abstract boolean gameIsReadyForAction();
    public abstract boolean getGameIsFinished();
    public abstract short getLatestRemoteActionId();
    public abstract boolean getRemoteAction();
    public abstract PlayerAction getRemoteActionPreview();
    public abstract RemoteInterface getRemoteInterface();
    public abstract void newGame();
    public abstract void pause();
    public abstract void sendLocalPlayerAction(int playerId,
                                               boolean compress,
                                               boolean launch,
                                               boolean swap,
                                               int keyCode,
                                               int launchColor,
                                               int nextColor,
                                               int newNextColor,
                                               int attackBarBubbles,
                                               byte attackBubbles[],
                                               double aimPosition);
    public abstract void setGameIsFinished();
    public abstract void setLocalChecksum(short checksum);
    public abstract void setRemoteChecksum(short checksum);
    public abstract void unPause();
    public abstract void updateNetworkStatus(NetworkStatus status);
  }

  /**
   * This class encapsulates player input action variables and methods.
   * <p>This is to provide a common interface to the game independent
   * of the input source.
   * @author Eric Fortin
   *
   */
  class PlayerInput extends VirtualInput {
    private boolean mCenter        = false;
    private boolean mDown          = false;
    private boolean mLeft          = false;
    private boolean mRight         = false;
    private boolean mUp            = false;
    private double  mTrackballDx   = 0;
    private boolean mTouchSwap     = false;
    private double  mTouchX;
    private double  mTouchY;
    private boolean mTouchFireATS  = false;
    private double  mTouchDxATS    = 0;
    private double  mTouchLastX    = 0;

    /**
     * Construct and configure this player input instance.
     * @param id - the player ID, e.g.,
     * <code>VirtualInput.PLAYER1</code>.
     * @param type - <code>true</code> if the player is a simulation.
     * @param remote - <code>true</code> if this player is playing on a
     * remote machine, <code>false</code> if this player is local.
     * @see VirtualInput
     */
    public PlayerInput(int id, boolean type, boolean remote) {
      init();
      configure(id, type, remote);
    }

    /**
     * Check if a center button press action is active.
     * @return True if the player pressed the center button.
     */
    public boolean actionCenter() {
      boolean tempCenter = mWasCenter;
      mWasCenter = false;
      return tempCenter;
    }

    /**
     * Check if a bubble launch action is active.
     * @return True if the player is launching a bubble.
     */
    public boolean actionUp() {
      boolean tempFire = mWasCenter || mWasUp;
      mWasCenter = false;
      mWasUp = false;
      return mCenter || mUp || tempFire;
    }

    /**
     * Check if a move left action is active.
     * @return True if the player is moving left.
     */
    public boolean actionLeft() {
      boolean tempLeft = mWasLeft;
      mWasLeft = false;
      return mLeft || tempLeft;
    }

    /**
     * Check if a move right action is active.
     * @return True if the player is moving right.
     */
    public boolean actionRight() {
      boolean tempRight = mWasRight;
      mWasRight = false;
      return mRight || tempRight;
    }

    /**
     * Check if a bubble swap action is active.
     * @return True if the player is swapping the launch bubble.
     */
    public boolean actionDown() {
      boolean tempSwap = mWasDown || mTouchSwap;
      mWasDown = false;
      mTouchSwap = false;
      return mDown || tempSwap;
    }

    /**
     * Check if a touchscreen initiated bubble launch is active.
     * @return True if the player is launching a bubble.
     */
    public boolean actionTouchFire() {
      boolean tempFire = mTouchFire;
      mTouchFire = false;
      return tempFire;
    }

    /**
     * Check if an ATS (aim-then-shoot) touchscreen initiated bubble
     * launch is active.
     * @return True if the player is launching a bubble.
     */
    public boolean actionTouchFireATS() {
      boolean tempFire = mTouchFireATS;
      mTouchFireATS = false;
      return tempFire;
    }

    /**
     * Based on the provided keypress, check if it corresponds to a new
     * player action.
     * @param keyCode
     * @return True if the current keypress indicates a new player action.
     */
    public boolean checkNewActionKeyPress(int keyCode) {
      return (!mLeft && !mRight && !mCenter && !mUp && !mDown) &&
             ((keyCode == KeyEvent.KEYCODE_DPAD_LEFT) ||
              (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) ||
              (keyCode == KeyEvent.KEYCODE_DPAD_CENTER) ||
              (keyCode == KeyEvent.KEYCODE_DPAD_UP) ||
              (keyCode == KeyEvent.KEYCODE_DPAD_DOWN));
    }

    public int getLastKeyCode() {
      int keyCode = KeyEvent.KEYCODE_UNKNOWN;

      if (mLeft) {
        keyCode = KeyEvent.KEYCODE_DPAD_LEFT;
      }
      else if (mRight) {
        keyCode = KeyEvent.KEYCODE_DPAD_RIGHT;
      }
      else if (mCenter) {
        keyCode = KeyEvent.KEYCODE_DPAD_CENTER;
      }
      else if (mUp) {
        keyCode = KeyEvent.KEYCODE_DPAD_UP;
      }
      else if (mDown) {
        keyCode = KeyEvent.KEYCODE_DPAD_DOWN;
      }

      return keyCode;
    }

    /**
     * Obtain the ATS (aim-then-shoot) touch horizontal position change.
     * @return The horizontal touch change in position.
     */
    public double getTouchDxATS() {
      double tempDx = mTouchDxATS;
      mTouchDxATS = 0;
      return tempDx;
    }

    /**
     * Obtain the horizontal touch position.
     * @return The horizontal touch position.
     */
    public double getTouchX() {
      return mTouchX;
    }

    /**
     * Obtain the vertical touch position.
     * @return The vertical touch position.
     */
    public double getTouchY() {
      return mTouchY;
    }

    /**
     * Obtain the trackball position change.
     * @return The trackball position change.
     */
    public double getTrackBallDx() {
      double tempDx = mTrackballDx;
      mTrackballDx = 0;
      return tempDx;
    }

    public void init() {
      this.init_vars();
      mTrackballDx  = 0;
      mTouchFire    = false;
      mTouchSwap    = false;
      mTouchFireATS = false;
      mTouchDxATS   = 0;
    }

    /**
     * Process key presses.
     * @param keyCode
     * @return <code>true</code> if the key press was processed,
     * <code>false</code> if not.
     */
    public boolean setKeyDown(int keyCode) {
      boolean handled = false;
      switch(keyCode) {
        case KeyEvent.KEYCODE_DPAD_LEFT:
          mLeft    = true;
          mWasLeft = true;
          handled  = true;
          break;
        case KeyEvent.KEYCODE_DPAD_RIGHT:
          mRight    = true;
          mWasRight = true;
          handled   = true;
          break;
        case KeyEvent.KEYCODE_DPAD_CENTER:
          mCenter    = true;
          mWasCenter = true;
          handled    = true;
          break;
        case KeyEvent.KEYCODE_DPAD_UP:
          mUp     = true;
          mWasUp  = true;
          handled = true;
          break;
        case KeyEvent.KEYCODE_DPAD_DOWN:
          mDown    = true;
          mWasDown = true;
          handled  = true;
          break;
        default:
          break;              
      }
      return handled;
    }

    /**
     * Process key releases.
     * @param keyCode
     * @return True if the key release was processed, false if not.
     */
    public boolean setKeyUp(int keyCode) {
      boolean handled = false;
      switch(keyCode) {
        case KeyEvent.KEYCODE_DPAD_LEFT:
          mLeft   = false;
          handled = true;
          break;
        case KeyEvent.KEYCODE_DPAD_RIGHT:
          mRight  = false;
          handled = true;
          break;
        case KeyEvent.KEYCODE_DPAD_CENTER:
          mCenter = false;
          handled = true;
          break;
        case KeyEvent.KEYCODE_DPAD_UP:
          mUp     = false;
          handled = true;
          break;
        case KeyEvent.KEYCODE_DPAD_DOWN:
          mDown   = false;
          handled = true;
          break;
        default:
          break;              
      }
      return handled;
    }

    public boolean setTouchEvent(int event, double x, double y) {
      boolean handled = false;
      if (mGameThread.mMode == stateEnum.RUNNING) {
        // Set the values used when Point To Shoot is on.
        if (event == MotionEvent.ACTION_DOWN) {
          if (y < GameThread.TOUCH_FIRE_Y_THRESHOLD) {
            mTouchFire = true;
            mTouchX = x;
            mTouchY = y;
          }
          else if (Math.abs(x - 318) <= GameThread.TOUCH_SWAP_X_THRESHOLD) {
            mTouchSwap = true;
          }
        }

        // Set the values used when Aim Then Shoot is on.
        if (event == MotionEvent.ACTION_DOWN) {
          if (y < GameThread.ATS_TOUCH_FIRE_Y_THRESHOLD) {
            mTouchFireATS = true;
          }
          mTouchLastX = x;
        }
        else if (event == MotionEvent.ACTION_MOVE) {
          if (y >= GameThread.ATS_TOUCH_FIRE_Y_THRESHOLD) {
            mTouchDxATS = (x - mTouchLastX) * GameThread.ATS_TOUCH_COEFFICIENT;
          }
          mTouchLastX = x;
        }
        handled = true;
      }
      return handled;
    }

    /**
     * Accumulate the change in trackball horizontal position.
     * @param trackBallDX
     */
    public void setTrackBallDx(double trackBallDX) {
      mTrackballDx += trackBallDX;
    }
  }

  class GameThread extends Thread {

    private static final int FRAME_DELAY = 40;

    public static final int    BACK_1P_X                  = 447;
    public static final int    BACK_1P_Y                  = 0;
    public static final int    BACK_2P_X                  = 287;
    public static final int    BACK_2P_Y                  = 0;
    public static final int    BACK_TOUCH_X               = 463;
    public static final int    BACK_TOUCH_Y               = 15;
    // Next song button, drawn over the penguin badge (single player).
    public static final int    NEXT_SONG_1P_X             = 162;
    public static final int    NEXT_SONG_1P_Y             = 0;
    /* The "Best" line: centred over the launcher, above the danger line. */
    public static final int    BEST_X                     = 318;
    public static final int    BEST_Y                     = 374;
    public static final int    BEST_TEXT_SIZE             = 13;
    public static final int    NEXT_SONG_TOUCH_X          = 178;
    public static final int    NEXT_SONG_TOUCH_Y          = 15;
    /*
     * 2 player: drawn over the local player's penguin badge (player 1
     * top left, player 2 top right of the 2 player background).  Touch
     * coordinates in 2 player games are background coordinates + 160.
     */
    public static final int    NEXT_SONG_2P_P1_X          = 0;
    public static final int    NEXT_SONG_2P_P2_X          = 606;
    public static final int    NEXT_SONG_2P_Y             = 0;
    // The middle of the pause / play button (see FrozenGame).
    public static final int    PAUSE_TOUCH_X              = FrozenGame.PAUSE_BUTTON_X + 16;
    public static final int    PAUSE_TOUCH_2P_X           = FrozenGame.PAUSE_BUTTON_2P_X + 16;
    public static final int    PAUSE_TOUCH_Y              = FrozenGame.PAUSE_BUTTON_Y + 16;
    public static final double PAUSE_TOUCH_THRESHOLD      = 20;
    public static final double TRACKBALL_COEFFICIENT      = 5;
    public static final double TOUCH_BUTTON_THRESHOLD     = 16;
    public static final double TOUCH_FIRE_Y_THRESHOLD     = 380;
    public static final double TOUCH_SWAP_X_THRESHOLD     = 14;
    /*
     * The "1 UP" / "2 UP" sign at the top (or Arcade's score sign over
     * it): tapping it swaps bubbles, for one-handed play with Point To
     * Shoot.  Touch coordinates; in 2 player games these are the 2
     * player background's + 160.
     */
    public static final int    SIGN_TOUCH_1P_X            = 318;
    public static final int    SIGN_TOUCH_2P_P1_X         = 318;
    public static final int    SIGN_TOUCH_2P_P2_X         = 643;
    public static final int    SIGN_TOUCH_MAX_Y           = 32;
    public static final double SIGN_TOUCH_X_THRESHOLD     = 40;
    public static final double SIGN_TOUCH_ARCADE_X_THRESHOLD = 55;
    public static final double ATS_TOUCH_COEFFICIENT      = 0.2;
    public static final double ATS_TOUCH_FIRE_Y_THRESHOLD = 350;

    private boolean mImagesReady = false;
    // Read by the game thread, written by the UI thread.
    private volatile boolean mRun = false;
    private boolean mShowNetwork = false;
    private boolean mShowScores  = false;
    private boolean mSurfaceOK   = false;

    private int    mDisplayDX;
    private int    mDisplayDY;
    private double mDisplayScale;
    /*
     * Rendering mode for the current surface.  GPU drawing
     * (lockHardwareCanvas, Android 8+) is used when enabled; if it fails
     * before ever working on this surface, drawing falls back to the
     * CPU.  A surface cannot switch back once it has drawn with the GPU.
     */
    private boolean mPreferHardware = true;
    private boolean mHardwareUsed   = false;
    private boolean mHardwareFailed = false;
    /*
     * GPU path extras: bitmaps stay at their original size and are
     * scaled while drawing (sharper, sub-pixel positioning, less
     * memory), and frames are drawn at the screen's refresh rate.
     */
    private boolean mDrawScaled = false;
    private volatile long mFrameNs = 1000000000L / 60;
    private static final int MAX_TICKS_PER_FRAME = 4;
    private int    mPlayer1DX;
    private int    mPlayer2DX;

    private stateEnum mMode;
    private stateEnum mModeWas;

    private Bitmap mBackButtonOrig;
    private Bitmap mNextSongButtonOrig;
    private Bitmap mBackgroundOrig;
    /*
     * Blurred copy of the background that fills the letterbox bars on
     * screens taller (or wider) than the game's 2:3 playfield.
     */
    private Bitmap mBarsBitmap = null;
    private Bitmap mBarsSource = null;
    private final Rect mBarsRect = new Rect();
    /* Screen area covered by the game's background image. */
    private final Rect mContentRect = new Rect();
    private Bitmap[] mBubblesOrig;
    private Bitmap[] mBubblesBlindOrig;
    private Bitmap[] mFrozenBubblesOrig;
    private Bitmap[] mTargetedBubblesOrig;
    private Bitmap mBubbleBlinkOrig;
    /*
     * The bubble set is loaded from high-resolution art (res/drawable-
     * nodpi/*_hd.png), HD_ASSET_SCALE times the game's own units.
     */
    private static final float HD_ASSET_SCALE = 4f;
    /*
     * Options: "Use Original Art" switches back to the original 32 px
     * bubble set.  Read when the game screen is created.
     */
    private final boolean mUseHdArt =
        !Prefs.get(mContext).getBoolean(KEY_ORIGINAL_ART, false);

    /** @return the HD resource, or the original when that is chosen. */
    private int art(int hdId, int originalId) {
      return mUseHdArt ? hdId : originalId;
    }

    /* Bitmaps loaded from HD (upscaled) art, drawn at 1/HD_ASSET_SCALE. */
    private final java.util.Set<Bitmap> mHdLoaded =
        java.util.Collections.newSetFromMap(
            new java.util.IdentityHashMap<Bitmap, Boolean>());

    /**
     * Load a bitmap from its HD version (unless original art is chosen)
     * and remember whether it is HD, so it is drawn at the right size.
     */
    private Bitmap loadArt(android.content.res.Resources res, int hdId,
                           int originalId, BitmapFactory.Options options) {
      Bitmap bmp = BitmapFactory.decodeResource(res, art(hdId, originalId),
                                                options);
      if (mUseHdArt && (bmp != null)) {
        mHdLoaded.add(bmp);
      }
      return bmp;
    }
    private final java.util.Set<Bitmap> mHdBitmaps =
        java.util.Collections.newSetFromMap(
            new java.util.IdentityHashMap<Bitmap, Boolean>());
    private Bitmap mGameWonOrig;
    private Bitmap mGameLostOrig;
    private Bitmap mGamePausedOrig;
    private Bitmap mHurryOrig;
    private Bitmap mPauseButtonOrig;
    private Bitmap mPlayButtonOrig;
    private Bitmap mPenguinsOrig;
    private Bitmap mPenguins2Orig;
    private Bitmap mCompressorHeadOrig;
    private Bitmap mCompressorOrig;
    private Bitmap mLifeOrig;
    private Bitmap mFontImageOrig;
    private Bitmap mBananaOrig;
    private Bitmap mTomatoOrig;
    private BmpWrap mBackButton;
    private BmpWrap mNextSongButton;
    private BmpWrap mBackground;
    private BmpWrap[] mBubbles;
    private BmpWrap[] mBubblesBlind;
    private BmpWrap[] mFrozenBubbles;
    private BmpWrap[] mTargetedBubbles;
    private BmpWrap mBubbleBlink;
    private BmpWrap mGameWon;
    private BmpWrap mGameLost;
    private BmpWrap mGamePaused;
    private BmpWrap mHurry;
    private BmpWrap mPauseButton;
    private BmpWrap mPlayButton;
    private BmpWrap mPenguins;
    private BmpWrap mPenguins2;
    private BmpWrap mCompressorHead;
    private BmpWrap mCompressor;
    private BmpWrap mLife;
    private BmpWrap mFontImage;
    private BmpWrap mBanana;
    private BmpWrap mTomato;

    private BubbleFont    mFont;
    /*
     * The "Best: ..." line on a one player game's playfield, looked up
     * again when the level or the latest score changes.
     */
    private final Paint mBestPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String      mBestText    = null;
    private int         mBestLevel   = -1;
    private long        mBestScoreId = -2;
    private Drawable      mLauncher;  // drawable because we rotate it
    private FrozenGame    mFrozenGame1;
    private FrozenGame    mFrozenGame2;
    private LevelManager  mLevelManager;
    private MalusBar      malusBar1;
    private MalusBar      malusBar2;
    private SoundManager  mSoundManager;
    private SurfaceHolder mSurfaceHolder;

    private final HighscoreManager mHighScoreManager;

    Vector<BmpWrap> mImageList;

    public GameThread(SurfaceHolder surfaceHolder) {
      //Log.i("frozen-bubble", "GameThread()");
      mSurfaceHolder = surfaceHolder;
      Resources res = mContext.getResources();
      setState(stateEnum.PAUSED);

      BitmapFactory.Options options = new BitmapFactory.Options();

      /*
       * The Options.inScaled field is only available starting at API 4.
       */
      try {
        Field f = options.getClass().getField("inScaled");
        f.set(options, Boolean.FALSE);
      } catch (Exception ignore) {}

      mBackButtonOrig = BitmapFactory.decodeResource(
          res, art(R.drawable.back_button_hd, R.drawable.back_button), options);
      mNextSongButtonOrig = BitmapFactory.decodeResource(
          res, art(R.drawable.next_song_button_hd, R.drawable.next_song_button), options);
      mBackgroundOrig = loadArt(res, R.drawable.background2_hd, R.drawable.background2, options);
      mBubblesOrig = new Bitmap[8];
      mBubblesOrig[0] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_1_hd, R.drawable.bubble_1), options);
      mBubblesOrig[1] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_2_hd, R.drawable.bubble_2), options);
      mBubblesOrig[2] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_3_hd, R.drawable.bubble_3), options);
      mBubblesOrig[3] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_4_hd, R.drawable.bubble_4), options);
      mBubblesOrig[4] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_5_hd, R.drawable.bubble_5), options);
      mBubblesOrig[5] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_6_hd, R.drawable.bubble_6), options);
      mBubblesOrig[6] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_7_hd, R.drawable.bubble_7), options);
      mBubblesOrig[7] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_8_hd, R.drawable.bubble_8), options);
      mBubblesBlindOrig = new Bitmap[8];
      mBubblesBlindOrig[0] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_colourblind_1_hd, R.drawable.bubble_colourblind_1), options);
      mBubblesBlindOrig[1] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_colourblind_2_hd, R.drawable.bubble_colourblind_2), options);
      mBubblesBlindOrig[2] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_colourblind_3_hd, R.drawable.bubble_colourblind_3), options);
      mBubblesBlindOrig[3] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_colourblind_4_hd, R.drawable.bubble_colourblind_4), options);
      mBubblesBlindOrig[4] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_colourblind_5_hd, R.drawable.bubble_colourblind_5), options);
      mBubblesBlindOrig[5] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_colourblind_6_hd, R.drawable.bubble_colourblind_6), options);
      mBubblesBlindOrig[6] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_colourblind_7_hd, R.drawable.bubble_colourblind_7), options);
      mBubblesBlindOrig[7] = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_colourblind_8_hd, R.drawable.bubble_colourblind_8), options);
      mFrozenBubblesOrig = new Bitmap[8];
      mFrozenBubblesOrig[0] = BitmapFactory.decodeResource(
        res, art(R.drawable.frozen_1_hd, R.drawable.frozen_1), options);
      mFrozenBubblesOrig[1] = BitmapFactory.decodeResource(
        res, art(R.drawable.frozen_2_hd, R.drawable.frozen_2), options);
      mFrozenBubblesOrig[2] = BitmapFactory.decodeResource(
        res, art(R.drawable.frozen_3_hd, R.drawable.frozen_3), options);
      mFrozenBubblesOrig[3] = BitmapFactory.decodeResource(
        res, art(R.drawable.frozen_4_hd, R.drawable.frozen_4), options);
      mFrozenBubblesOrig[4] = BitmapFactory.decodeResource(
        res, art(R.drawable.frozen_5_hd, R.drawable.frozen_5), options);
      mFrozenBubblesOrig[5] = BitmapFactory.decodeResource(
        res, art(R.drawable.frozen_6_hd, R.drawable.frozen_6), options);
      mFrozenBubblesOrig[6] = BitmapFactory.decodeResource(
        res, art(R.drawable.frozen_7_hd, R.drawable.frozen_7), options);
      mFrozenBubblesOrig[7] = BitmapFactory.decodeResource(
        res, art(R.drawable.frozen_8_hd, R.drawable.frozen_8), options);
      mTargetedBubblesOrig = new Bitmap[6];
      mTargetedBubblesOrig[0] = BitmapFactory.decodeResource(
        res, art(R.drawable.fixed_1_hd, R.drawable.fixed_1), options);
      mTargetedBubblesOrig[1] = BitmapFactory.decodeResource(
        res, art(R.drawable.fixed_2_hd, R.drawable.fixed_2), options);
      mTargetedBubblesOrig[2] = BitmapFactory.decodeResource(
        res, art(R.drawable.fixed_3_hd, R.drawable.fixed_3), options);
      mTargetedBubblesOrig[3] = BitmapFactory.decodeResource(
        res, art(R.drawable.fixed_4_hd, R.drawable.fixed_4), options);
      mTargetedBubblesOrig[4] = BitmapFactory.decodeResource(
        res, art(R.drawable.fixed_5_hd, R.drawable.fixed_5), options);
      mTargetedBubblesOrig[5] = BitmapFactory.decodeResource(
        res, art(R.drawable.fixed_6_hd, R.drawable.fixed_6), options);
      mBubbleBlinkOrig = BitmapFactory.decodeResource(
        res, art(R.drawable.bubble_blink_hd, R.drawable.bubble_blink), options);
      markHdBubbleBitmaps();
      mGameWonOrig = loadArt(res, R.drawable.win_panel_hd, R.drawable.win_panel, options);
      mGameLostOrig = loadArt(res, R.drawable.lose_panel_hd, R.drawable.lose_panel, options);
      mGamePausedOrig = loadArt(res, R.drawable.pause_panel_hd, R.drawable.pause_panel, options);
      mHurryOrig = loadArt(res, R.drawable.hurry_hd, R.drawable.hurry, options);
      mPauseButtonOrig = BitmapFactory.decodeResource(
        res, art(R.drawable.pause_button_hd, R.drawable.pause_button), options);
      mPlayButtonOrig = BitmapFactory.decodeResource(
        res, art(R.drawable.play_button_hd, R.drawable.play_button), options);
      mPenguinsOrig = loadArt(res, R.drawable.penguins_hd, R.drawable.penguins, options);
      mPenguins2Orig = loadArt(res, R.drawable.penguins2_hd, R.drawable.penguins2, options);
      mCompressorHeadOrig = loadArt(res, R.drawable.compressor_hd, R.drawable.compressor, options);
      mCompressorOrig = loadArt(res, R.drawable.compressor_body_hd, R.drawable.compressor_body, options);
      mLifeOrig = BitmapFactory.decodeResource(
        res, R.drawable.life, options);
      mFontImageOrig = loadArt(res, R.drawable.bubble_font_hd, R.drawable.bubble_font, options);
      mBananaOrig = BitmapFactory.decodeResource(
        res, art(R.drawable.banana_hd, R.drawable.banana), options);
      mTomatoOrig = BitmapFactory.decodeResource(
        res, art(R.drawable.tomato_hd, R.drawable.tomato), options);

      mImageList = new Vector<BmpWrap>();

      mBubbles = new BmpWrap[8];
      for (int i = 0; i < mBubbles.length; i++) {
        mBubbles[i] = NewBmpWrap();
      }

      mBubblesBlind = new BmpWrap[8];
      for (int i = 0; i < mBubblesBlind.length; i++) {
        mBubblesBlind[i] = NewBmpWrap();
      }

      mFrozenBubbles = new BmpWrap[8];
      for (int i = 0; i < mFrozenBubbles.length; i++) {
        mFrozenBubbles[i] = NewBmpWrap();
      }

      mTargetedBubbles = new BmpWrap[6];
      for (int i = 0; i < mTargetedBubbles.length; i++) {
        mTargetedBubbles[i] = NewBmpWrap();
      }

      mBackButton     = NewBmpWrap();
      mNextSongButton = NewBmpWrap();
      mBackground     = NewBmpWrap();
      mBubbleBlink    = NewBmpWrap();
      mGameWon        = NewBmpWrap();
      mGameLost       = NewBmpWrap();
      mGamePaused     = NewBmpWrap();
      mHurry          = NewBmpWrap();
      mPauseButton    = NewBmpWrap();
      mPlayButton     = NewBmpWrap();
      mPenguins       = NewBmpWrap();
      mPenguins2      = NewBmpWrap();
      mCompressorHead = NewBmpWrap();
      mCompressor     = NewBmpWrap();
      mLife           = NewBmpWrap();
      mFontImage      = NewBmpWrap();
      mBanana         = NewBmpWrap();
      mTomato         = NewBmpWrap();

      mFont             = new BubbleFont(mFontImage);
      mLauncher         = res.getDrawable(art(R.drawable.launcher_hd, R.drawable.launcher),
                                          null);
      mSoundManager     = new SoundManager(mContext);

      /*
       * Load game sound effects.
       */
      mSoundManager.loadSound("applause",      R.raw.applause     );
      mSoundManager.loadSound("destroy_group", R.raw.destroy_group);
      mSoundManager.loadSound("hurry",         R.raw.hurry        );
      mSoundManager.loadSound("launch",        R.raw.launch       );
      mSoundManager.loadSound("lose",          R.raw.lose         );
      mSoundManager.loadSound("newroot_solo",  R.raw.newroot_solo );
      mSoundManager.loadSound("noh",           R.raw.noh          );
      mSoundManager.loadSound("rebound",       R.raw.rebound      );
      mSoundManager.loadSound("stick",         R.raw.stick        );
      mSoundManager.loadSound("whip",          R.raw.whip         );

      /*
       * Only keep a high score database when the opponent is the CPU.
       */
      if (mRemoteInput.isCPU) {
        mHighScoreManager = new HighscoreManager(getContext(),
                                                 HighscoreManager.
                                                 MULTIPLAYER_DATABASE_NAME);
      }
      else {
        mHighScoreManager = null;
      }

      /*
       * A different field each game for local and vs CPU games (the seed
       * was always 0, so every game started the same).  Network games
       * keep the fixed seed: both phones must build the same field.
       */
      long seed = (gameLocale == FrozenBubble.LOCALE_LOCAL) ?
                  System.nanoTime() : 0;
      mLevelManager = new LevelManager(seed, FrozenBubble.getDifficulty());
      newGame(false);
    }

    public GameThread(SurfaceHolder surfaceHolder, byte[] customLevels,
                      int startingLevel, boolean arcadeGame) {
      //Log.i("frozen-bubble", "GameThread()");
      mSurfaceHolder = surfaceHolder;
      Resources res = mContext.getResources();
      setState(stateEnum.PAUSED);

      BitmapFactory.Options options = new BitmapFactory.Options();

      /*
       *  The Options.inScaled field is only available starting at API 4.
       */
      try {
        Field f = options.getClass().getField("inScaled");
        f.set(options, Boolean.FALSE);
      } catch (Exception ignore) {}

      mBackButtonOrig = BitmapFactory.decodeResource(
          res, art(R.drawable.back_button_hd, R.drawable.back_button), options);
      mNextSongButtonOrig = BitmapFactory.decodeResource(
          res, art(R.drawable.next_song_button_hd, R.drawable.next_song_button), options);
      mBackgroundOrig = loadArt(res, R.drawable.background_hd, R.drawable.background, options);
      mBubblesOrig = new Bitmap[8];
      mBubblesOrig[0] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_1_hd, R.drawable.bubble_1), options);
      mBubblesOrig[1] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_2_hd, R.drawable.bubble_2), options);
      mBubblesOrig[2] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_3_hd, R.drawable.bubble_3), options);
      mBubblesOrig[3] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_4_hd, R.drawable.bubble_4), options);
      mBubblesOrig[4] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_5_hd, R.drawable.bubble_5), options);
      mBubblesOrig[5] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_6_hd, R.drawable.bubble_6), options);
      mBubblesOrig[6] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_7_hd, R.drawable.bubble_7), options);
      mBubblesOrig[7] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_8_hd, R.drawable.bubble_8), options);
      mBubblesBlindOrig = new Bitmap[8];
      mBubblesBlindOrig[0] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_colourblind_1_hd, R.drawable.bubble_colourblind_1), options);
      mBubblesBlindOrig[1] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_colourblind_2_hd, R.drawable.bubble_colourblind_2), options);
      mBubblesBlindOrig[2] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_colourblind_3_hd, R.drawable.bubble_colourblind_3), options);
      mBubblesBlindOrig[3] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_colourblind_4_hd, R.drawable.bubble_colourblind_4), options);
      mBubblesBlindOrig[4] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_colourblind_5_hd, R.drawable.bubble_colourblind_5), options);
      mBubblesBlindOrig[5] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_colourblind_6_hd, R.drawable.bubble_colourblind_6), options);
      mBubblesBlindOrig[6] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_colourblind_7_hd, R.drawable.bubble_colourblind_7), options);
      mBubblesBlindOrig[7] = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_colourblind_8_hd, R.drawable.bubble_colourblind_8), options);
      mFrozenBubblesOrig = new Bitmap[8];
      mFrozenBubblesOrig[0] = BitmapFactory.decodeResource(
          res, art(R.drawable.frozen_1_hd, R.drawable.frozen_1), options);
      mFrozenBubblesOrig[1] = BitmapFactory.decodeResource(
          res, art(R.drawable.frozen_2_hd, R.drawable.frozen_2), options);
      mFrozenBubblesOrig[2] = BitmapFactory.decodeResource(
          res, art(R.drawable.frozen_3_hd, R.drawable.frozen_3), options);
      mFrozenBubblesOrig[3] = BitmapFactory.decodeResource(
          res, art(R.drawable.frozen_4_hd, R.drawable.frozen_4), options);
      mFrozenBubblesOrig[4] = BitmapFactory.decodeResource(
          res, art(R.drawable.frozen_5_hd, R.drawable.frozen_5), options);
      mFrozenBubblesOrig[5] = BitmapFactory.decodeResource(
          res, art(R.drawable.frozen_6_hd, R.drawable.frozen_6), options);
      mFrozenBubblesOrig[6] = BitmapFactory.decodeResource(
          res, art(R.drawable.frozen_7_hd, R.drawable.frozen_7), options);
      mFrozenBubblesOrig[7] = BitmapFactory.decodeResource(
          res, art(R.drawable.frozen_8_hd, R.drawable.frozen_8), options);
      mTargetedBubblesOrig = new Bitmap[6];
      mTargetedBubblesOrig[0] = BitmapFactory.decodeResource(
          res, art(R.drawable.fixed_1_hd, R.drawable.fixed_1), options);
      mTargetedBubblesOrig[1] = BitmapFactory.decodeResource(
          res, art(R.drawable.fixed_2_hd, R.drawable.fixed_2), options);
      mTargetedBubblesOrig[2] = BitmapFactory.decodeResource(
          res, art(R.drawable.fixed_3_hd, R.drawable.fixed_3), options);
      mTargetedBubblesOrig[3] = BitmapFactory.decodeResource(
          res, art(R.drawable.fixed_4_hd, R.drawable.fixed_4), options);
      mTargetedBubblesOrig[4] = BitmapFactory.decodeResource(
          res, art(R.drawable.fixed_5_hd, R.drawable.fixed_5), options);
      mTargetedBubblesOrig[5] = BitmapFactory.decodeResource(
          res, art(R.drawable.fixed_6_hd, R.drawable.fixed_6), options);
      mBubbleBlinkOrig = BitmapFactory.decodeResource(
          res, art(R.drawable.bubble_blink_hd, R.drawable.bubble_blink), options);
      markHdBubbleBitmaps();
      mGameWonOrig = loadArt(res, R.drawable.win_panel_hd, R.drawable.win_panel, options);
      mGameLostOrig = loadArt(res, R.drawable.lose_panel_hd, R.drawable.lose_panel, options);
      mGamePausedOrig = loadArt(res, R.drawable.pause_panel_hd, R.drawable.pause_panel, options);
      mHurryOrig = loadArt(res, R.drawable.hurry_hd, R.drawable.hurry, options);
      // The pause icon too: the original 1 player game only showed the
      // play icon (while paused), so there was nothing to see or tap.
      mPauseButtonOrig = BitmapFactory.decodeResource(
          res, art(R.drawable.pause_button_hd, R.drawable.pause_button), options);
      mPlayButtonOrig = BitmapFactory.decodeResource(
          res, art(R.drawable.play_button_hd, R.drawable.play_button), options);
      mPenguinsOrig = loadArt(res, R.drawable.penguins_hd, R.drawable.penguins, options);
      mPenguins2Orig = null;
      mCompressorHeadOrig = loadArt(res, R.drawable.compressor_hd, R.drawable.compressor, options);
      mCompressorOrig = loadArt(res, R.drawable.compressor_body_hd, R.drawable.compressor_body, options);
      mLifeOrig = BitmapFactory.decodeResource(
           res, R.drawable.life, options);
      mFontImageOrig = loadArt(res, R.drawable.bubble_font_hd, R.drawable.bubble_font, options);
      mBananaOrig = null;
      mTomatoOrig = null;

      mImageList = new Vector<BmpWrap>();

      mBubbles = new BmpWrap[8];
      for (int i = 0; i < mBubbles.length; i++) {
        mBubbles[i] = NewBmpWrap();
      }

      mBubblesBlind = new BmpWrap[8];
      for (int i = 0; i < mBubblesBlind.length; i++) {
        mBubblesBlind[i] = NewBmpWrap();
      }

      mFrozenBubbles = new BmpWrap[8];
      for (int i = 0; i < mFrozenBubbles.length; i++) {
        mFrozenBubbles[i] = NewBmpWrap();
      }

      mTargetedBubbles = new BmpWrap[6];
      for (int i = 0; i < mTargetedBubbles.length; i++) {
        mTargetedBubbles[i] = NewBmpWrap();
      }

      mBackButton     = NewBmpWrap();
      mNextSongButton = NewBmpWrap();
      mBackground     = NewBmpWrap();
      mBubbleBlink    = NewBmpWrap();
      mGameWon        = NewBmpWrap();
      mGameLost       = NewBmpWrap();
      mGamePaused     = NewBmpWrap();
      mHurry          = NewBmpWrap();
      mPauseButton    = NewBmpWrap();
      mPlayButton     = NewBmpWrap();
      mPenguins       = NewBmpWrap();
      mPenguins2      = null;
      mCompressorHead = NewBmpWrap();
      mCompressor     = NewBmpWrap();
      mLife           = NewBmpWrap();
      mFontImage      = NewBmpWrap();
      mBanana         = null;
      mTomato         = null;

      mFont             = new BubbleFont(mFontImage);
      mLauncher         = res.getDrawable(art(R.drawable.launcher_hd, R.drawable.launcher),
                                          null);
      mSoundManager     = new SoundManager(mContext);
      mSoundManager.setMuted(mDemo);

      /*
       * Load game sound effects.
       */
      mSoundManager.loadSound("applause",      R.raw.applause     );
      mSoundManager.loadSound("destroy_group", R.raw.destroy_group);
      mSoundManager.loadSound("hurry",         R.raw.hurry        );
      mSoundManager.loadSound("launch",        R.raw.launch       );
      mSoundManager.loadSound("lose",          R.raw.lose         );
      mSoundManager.loadSound("newroot_solo",  R.raw.newroot_solo );
      mSoundManager.loadSound("noh",           R.raw.noh          );
      mSoundManager.loadSound("rebound",       R.raw.rebound      );
      mSoundManager.loadSound("stick",         R.raw.stick        );
      mSoundManager.loadSound("whip",          R.raw.whip         );

      if (arcadeGame) {
        // The demo game keeps no scores.
        mHighScoreManager = mDemo ? null :
            new HighscoreManager(getContext(),
                                 HighscoreManager.ARCADE_DATABASE_NAME);
        mLevelManager = new LevelManager(System.currentTimeMillis(),
                                         FrozenBubble.getDifficulty());
      }
      else {
        // The Daily Puzzle keeps its own scores (see DailyPuzzle), and
        // levels from a level editor keep none: neither may save into the
        // current pack's best scores (they used to, under the same level
        // numbers, showing stars for levels never played).
        mCustomLevels = (customLevels != null);
        mHighScoreManager =
            ((FrozenBubble.dailyDate != null) || mCustomLevels) ? null :
            new HighscoreManager(getContext(),
                com.efortin.frozenbubble.LevelPacks.dbName(
                    com.efortin.frozenbubble.LevelPacks.current(mContext)));
        if (null == customLevels) {
          try {
            // The chosen level pack (Original: assets/levels.txt).
            String pack   = com.efortin.frozenbubble.LevelPacks.current(mContext);
            byte[] levels = com.efortin.frozenbubble.LevelPacks.load(mContext, pack);
            startingLevel = FrozenBubble.getPuzzleLevel(mContext, pack);
            mLevelManager = new LevelManager(levels, startingLevel);
          } catch (IOException e) {
            /*
             *  Should never happen.
             */
            throw new RuntimeException(e);
          }
        }
        else {
          /*
           *  We were launched by the level editor.
           */
          mLevelManager = new LevelManager(customLevels, startingLevel);
        }
      }

      newGame(false);
    }

    public void cleanUp() {
      synchronized(mSurfaceHolder) {
        /*
         * I don't really understand why all this is necessary.
         * I used to get a crash (an out-of-memory error) once every six or
         * seven times I started the game.  I googled the error and someone
         * said you have to call recycle() on all the bitmaps and set
         * the pointers to null to facilitate garbage collection.  So I did
         * and the crashes went away.
         */
        mImagesReady = false;
        mFrozenGame1 = null;
        mFrozenGame2 = null;

        mBackButtonOrig.recycle();
        mBackButtonOrig = null;
        if (mNextSongButtonOrig != null) {
          mNextSongButtonOrig.recycle();
          mNextSongButtonOrig = null;
        }

        mBackgroundOrig.recycle();
        mBackgroundOrig = null;
        if (mBarsBitmap != null) {
          mBarsBitmap.recycle();
          mBarsBitmap = null;
        }
        mBarsSource = null;

        for (int i = 0; i < mBubblesOrig.length; i++) {
          mBubblesOrig[i].recycle();
          mBubblesOrig[i] = null;
        }
        mBubblesOrig = null;

        for (int i = 0; i < mBubblesBlindOrig.length; i++) {
          mBubblesBlindOrig[i].recycle();
          mBubblesBlindOrig[i] = null;
        }
        mBubblesBlindOrig = null;

        for (int i = 0; i < mFrozenBubblesOrig.length; i++) {
          mFrozenBubblesOrig[i].recycle();
          mFrozenBubblesOrig[i] = null;
        }
        mFrozenBubblesOrig = null;

        for (int i = 0; i < mTargetedBubblesOrig.length; i++) {
          mTargetedBubblesOrig[i].recycle();
          mTargetedBubblesOrig[i] = null;
        }
        mTargetedBubblesOrig = null;

        mBubbleBlinkOrig.recycle();
        mBubbleBlinkOrig = null;
        mGameWonOrig.recycle();
        mGameWonOrig = null;
        mGameLostOrig.recycle();
        mGameLostOrig = null;
        mGamePausedOrig.recycle();
        mGamePausedOrig = null;
        mHurryOrig.recycle();
        mHurryOrig = null;
        if (mPauseButtonOrig != null) {
          mPauseButtonOrig.recycle();
        }
        mPauseButtonOrig = null;
        if (mPlayButtonOrig != null) {
          mPlayButtonOrig.recycle();
        }
        mPlayButtonOrig = null;
        mPenguinsOrig.recycle();
        mPenguinsOrig = null;
        if (mPenguins2Orig != null) {
          mPenguins2Orig.recycle();
        }
        mPenguins2Orig = null;
        mCompressorHeadOrig.recycle();
        mCompressorHeadOrig = null;
        mCompressorOrig.recycle();
        mCompressorOrig = null;
        mLifeOrig.recycle();
        mLifeOrig = null;
        mFontImageOrig.recycle();
        mFontImageOrig = null;
        if (mBananaOrig != null) {
          mBananaOrig.recycle();
        }
        mBananaOrig = null;
        if (mTomatoOrig != null) {
          mTomatoOrig.recycle();
        }
        mTomatoOrig = null;

        /*
         * All the scalable bitmaps are located within the image list,
         * so recycling all the bitmaps in this list ensures they are
         * all recycled.
         */
        int size = mImageList.size();
        while (size > 0) {
          BmpWrap bmpWrap = mImageList.elementAt(--size);
          /*
           * If the bitmaps were not scaled, then they will already have
           * been recycled.
           */
          if (bmpWrap.bmp != null) {
            bmpWrap.bmp.recycle();
          }
          bmpWrap.bmp = null;
        }
        mImageList.clear();
        mImageList = null;

        mBackButton = null;
        mNextSongButton = null;
        mBackground = null;

        for (int i = 0; i < mBubbles.length; i++) {
          mBubbles[i] = null;
        }
        mBubbles = null;

        for (int i = 0; i < mBubblesBlind.length; i++) {
          mBubblesBlind[i] = null;
        }
        mBubblesBlind = null;

        for (int i = 0; i < mFrozenBubbles.length; i++) {
          mFrozenBubbles[i] = null;
        }
        mFrozenBubbles = null;

        for (int i = 0; i < mTargetedBubbles.length; i++) {
          mTargetedBubbles[i] = null;
        }
        mTargetedBubbles = null;

        mBubbleBlink    = null;
        mGameWon        = null;
        mGameLost       = null;
        mGamePaused     = null;
        mHurry          = null;
        mPauseButton    = null;
        mPlayButton     = null;
        mPenguins       = null;
        mPenguins2      = null;
        mCompressorHead = null;
        mCompressor     = null;
        mLife           = null;
        mFontImage      = null;
        mBanana         = null;
        mTomato         = null;

        mSoundManager.cleanUp();
        mSoundManager = null;
        mLevelManager = null;

        if (mHighScoreManager != null) {
          mHighScoreManager.close();
        }
      }
    }

    /**
     * Screen shake (Options &rarr; Effects): offset the playfield, and
     * zoom in just enough that its edges never show.
     */
    private void applyScreenShake(Canvas canvas) {
      float sx = Effects.shakeOffset(0);
      float sy = Effects.shakeOffset(1);
      if ((sx == 0f) && (sy == 0f)) {
        return;
      }
      int size = Math.min(mContentRect.width(), mContentRect.height());
      if (size <= 0) {
        return;
      }
      float shift = (float) (Effects.MAX_SHAKE * mDisplayScale);
      float zoom  = 1f + ((2f * shift) / size);
      canvas.scale(zoom, zoom, mContentRect.exactCenterX(),
                   mContentRect.exactCenterY());
      canvas.translate((float) (sx * mDisplayScale),
                       (float) (sy * mDisplayScale));
    }

    private void doDraw(Canvas canvas) {
      //Log.i("frozen-bubble", "doDraw()");
      if (!mImagesReady) {
        //Log.i("frozen-bubble", "!mImagesReady, returning");
        return;
      }
      drawLetterboxBars(canvas);
      /*
       * Keep everything the game draws inside its own area.  Bubbles
       * waiting above the playfield and the compressor's upper body are
       * drawn above the top edge, which was off-screen on the 2:3
       * phones the game was designed for but is visible on taller ones.
       */
      canvas.save();
      canvas.clipRect(mContentRect);
      Effects.updateBeat();
      applyScreenShake(canvas);
      drawBackground(canvas);
      holdParBannerWhilePaused();
      if (numPlayers == 1) {
        drawBestScore(canvas);
        drawShotsLeft(canvas);
      }
      if (mFrozenGame1 != null) {
        mFrozenGame1.paint(canvas, mDisplayScale, mPlayer1DX, mDisplayDY);
      }
      if ((numPlayers == 1) && !FrozenBubble.arcadeGame) {
        drawParBanner(canvas);
      }
      if (FrozenBubble.arcadeGame) {
        drawDifficulty(canvas);
        if (numPlayers == 1) {
          // Over the bubbles, so the score always shows (new rows slide
          // in under it).
          drawScoreSign(canvas);
          drawScoreEffects(canvas);
          drawSwapDenied(canvas);
        }
      }
      else if (numPlayers > 1) {
        if (mFrozenGame2 != null) {
          mFrozenGame2.paint(canvas, mDisplayScale, mPlayer2DX, mDisplayDY);
        }
        drawWinTotals(canvas);
      }
      else {
        drawLevelNumber(canvas);
      }
      canvas.restore();
      if (mMenuDim && (mMode == stateEnum.PAUSED)) {
        canvas.drawColor(MENU_DIM_COLOR);
      }
    }

    /**
     * Process key presses.  This must be allowed to run regardless of
     * the game state to correctly handle initial game conditions.
     * <p>TODO: Early versions of Android have a bug related to handling
     * key events from multiple inputs, in that it does not check the
     * input source upon an <code>onKeyDown</code> event and it does not
     * issue an <code>onKeyDown</code> event if a separate input
     * source a key press with the same key code as the previous input
     * without an intervening <code>onKeyUp</code> event.  At some
     * point, a workaround needs to be implemented, or the application
     * should be migrated to a version of Android without the bug.
     * @param keyCode - the static KeyEvent key identifier.
     * @param deviceId - the source device ID.
     * @return - <code>true</code> if the key action is processed.
     * @see android.view.View#onKeyDown(int, android.view.KeyEvent)
     */
    boolean doKeyDown(int keyCode, int deviceId) {
      boolean handled = false;
      // Fire (the game fires on D-pad up or centre) on a running
      // level's start banner only closes the banner.
      if (((keyCode == KeyEvent.KEYCODE_DPAD_UP) ||
           (keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) &&
          !isRemoteInput(deviceId) && dismissParBanner()) {
        return true;
      }
      /*
       * If this input came from a second connected gamepad, then it
       * came from player 2.
       */
      if (isRemoteInput(deviceId)) {
        /*
         * Only update the game state if this is a fresh key press.
         */
        if (mRemoteInput.checkNewActionKeyPress(keyCode))
          updateStateOnEvent(null);

        /*
         * Process the key press if it is a function key.
         */
        toggleKeyPress(keyCode, true, true);

        /*
         * Process the key press if it is a game input key, except if a
         * level is being started.  This is so we do not get an
         * inadvertent bubble launch.
         */
        if (!levelStarted) {
          if (mRemoteInput.playerID == VirtualInput.PLAYER1) {
            synchronized(input1Lock) {
              mRemoteInput.setKeyUp(mRemoteInput.getLastKeyCode());
              handled = mRemoteInput.setKeyDown(keyCode);
            }
          }
          else {
            synchronized(input2Lock) {
              mRemoteInput.setKeyUp(mRemoteInput.getLastKeyCode());
              handled = mRemoteInput.setKeyDown(keyCode);
            }
          }
        }
      }
      else {
        /*
         * Only update the game state if this is a fresh key press.
         */
        if (mLocalInput.checkNewActionKeyPress(keyCode))
          updateStateOnEvent(null);

        /*
         * Process the key press if it is a function key.
         */
        toggleKeyPress(keyCode, true, true);

        /*
         * Process the key press if it is a game input key, except if a
         * level is being started.  This is so we do not get an
         * inadvertent bubble launch.
         */
        if (!levelStarted) {
          if (mLocalInput.playerID == VirtualInput.PLAYER1) {
            synchronized(input1Lock) {
              mLocalInput.setKeyUp(mLocalInput.getLastKeyCode());
              handled = mLocalInput.setKeyDown(keyCode);
            }
          }
          else {
            synchronized(input2Lock) {
              mLocalInput.setKeyUp(mLocalInput.getLastKeyCode());
              handled = mLocalInput.setKeyDown(keyCode);
            }
          }
        }
      }

      return handled;
    }

    /**
     * Process key releases.  This must be allowed to run regardless of
     * the game state in order to properly clear key presses.
     * @param deviceId - the input source device identifier.
     * @return - <code>true</code> if the key action is processed.
     * @see android.view.View#onKeyUp(int, android.view.KeyEvent)
     */
    boolean doKeyUp(int deviceId) {
      boolean handled = false;
      /*
       * Process a key up event by simply clearing the last key pressed.
       * TODO: Early versions of Android have a bug related to handling
       * key events from multiple inputs, in that it does not check the
       * input source upon an <code>onKeyUp</code> event and clears all
       * <code>onKeyDown</code> event occurrences.  Thus the only
       * recourse is to clear all local key presses upon a key up event.
       * When multiple keys are pressed simultaneously, we we only get
       * an <code>onKeyUp</code> event after the first key release.  At
       * some point, a proper workaround needs to be implemented, or the
       * application should be migrated to a version of Android without
       * the bug.
       */
      if (isRemoteInput(deviceId)) {
        if (mRemoteInput.playerID == VirtualInput.PLAYER1) {
          synchronized(input1Lock) {
            handled = mRemoteInput.setKeyUp(mRemoteInput.getLastKeyCode());
          }
        }
        else {
          synchronized(input2Lock) {
            handled = mRemoteInput.setKeyUp(mRemoteInput.getLastKeyCode());
          }
        }
      }
      else {
        if (mLocalInput.playerID == VirtualInput.PLAYER1) {
          synchronized(input1Lock) {
            handled = mLocalInput.setKeyUp(mLocalInput.getLastKeyCode());
          }
        }
        else {
          synchronized(input2Lock) {
            handled = mLocalInput.setKeyUp(mLocalInput.getLastKeyCode());
          }
        }
      }

      return handled;
    }

    /**
     * This method handles screen touch motion events.
     * <p>This method will be called three times in succession for each
     * touch, to process <code>ACTION_DOWN</code>,
     * <code>ACTION_UP</code>, and <code>ACTION_MOVE</code>.
     * @param event - the motion event.
     * @return <code>true</code> if the event was handled.
     */
    boolean doTouchEvent(MotionEvent event) {
      boolean handled = false;
      double  x_offset;
      double  x       = xFromScr(event.getX());
      double  y       = yFromScr(event.getY());

      if (mLocalInput.playerID == VirtualInput.PLAYER2) {
        x_offset = -318;
      }
      else {
        x_offset = 0;
      }

      /*
       * Check for a back button sprite press.
       */
      if (event.getAction() == MotionEvent.ACTION_DOWN) {
        if ((Math.abs(x - BACK_TOUCH_X) <= TOUCH_BUTTON_THRESHOLD) &&
            (Math.abs(y - BACK_TOUCH_Y) <= TOUCH_BUTTON_THRESHOLD)) {
          if (mGameListener != null) {
            mGameListener.onGameEvent(eventEnum.GAME_EXIT);
            return true;
          }
        }
      }

      /*
       * Check for a pause button sprite press.  This will toggle the
       * pause button sprite between pause and play.  If the game was
       * previously paused by the pause button, ignore screen touches
       * that aren't on the pause button sprite.
       */
      if (event.getAction() == MotionEvent.ACTION_DOWN) {
        int pauseTouchX = (numPlayers > 1) ? PAUSE_TOUCH_2P_X : PAUSE_TOUCH_X;
        if ((Math.abs(x - pauseTouchX) <= PAUSE_TOUCH_THRESHOLD) &&
            (Math.abs(y - PAUSE_TOUCH_Y) <= PAUSE_TOUCH_THRESHOLD)) {
          toggleKeyPress(KeyEvent.KEYCODE_P, false, true);
        }
        else if (toggleKeyState(KeyEvent.KEYCODE_P)) {
          return false;
        }
      }

      /*
       * Check for a next song button press (while playing).  Shots fire
       * on touch down, so returning here also keeps this tap from
       * launching a bubble.
       */
      int nextSongTouchX = (numPlayers > 1) ? (nextSong2pX() + 16 + 160)
                                            : NEXT_SONG_TOUCH_X;
      if ((mMode == stateEnum.RUNNING) &&
          (event.getAction() == MotionEvent.ACTION_DOWN) &&
          (Math.abs(x - nextSongTouchX) <= TOUCH_BUTTON_THRESHOLD) &&
          (Math.abs(y - NEXT_SONG_TOUCH_Y) <= TOUCH_BUTTON_THRESHOLD)) {
        if (mGameListener != null) {
          mGameListener.onGameEvent(eventEnum.NEXT_SONG);
        }
        return true;
      }

      /*
       * A tap on the player's sign at the top swaps bubbles, like a tap
       * on the next bubble.  Returning here keeps it from also firing.
       */
      if ((mMode == stateEnum.RUNNING) &&
          (event.getAction() == MotionEvent.ACTION_DOWN) &&
          isOnSwapSign(x, y)) {
        if (mLocalInput instanceof PlayerInput) {
          synchronized((mLocalInput.playerID == VirtualInput.PLAYER1) ?
                       input1Lock : input2Lock) {
            ((PlayerInput) mLocalInput).mTouchSwap = true;
          }
        }
        return true;
      }

      /*
       * The start banner of a running level: the first touch only closes
       * it (shots fire on touch down), and the rest of that touch is
       * swallowed so it can't aim or fire either.
       */
      if (mSwallowTouch) {
        if ((event.getAction() == MotionEvent.ACTION_UP) ||
            (event.getAction() == MotionEvent.ACTION_CANCEL)) {
          mSwallowTouch = false;
        }
        return true;
      }
      if ((event.getAction() == MotionEvent.ACTION_DOWN) &&
          dismissParBanner()) {
        mSwallowTouch = true;
        return true;
      }

      /*
       * Update the game state (paused, running, etc.) if necessary.
       */
      if(updateStateOnEvent(event)) {
        return true;
      }

      /*
       * If the game is running and the pause button sprite was pressed,
       * pause the game.
       */
      if ((mMode == stateEnum.RUNNING) &&
          (toggleKeyState(KeyEvent.KEYCODE_P))) {
        pause();
      }

      /*
       * Process the screen touch event.
       */
      if (mLocalInput.playerID == VirtualInput.PLAYER1) {
        synchronized(input1Lock) {
          handled = mLocalInput.setTouchEvent(event.getAction(), x + x_offset, y);
        }
      }
      else {
        synchronized(input2Lock) {
          handled = mLocalInput.setTouchEvent(event.getAction(), x + x_offset, y);
        }
      }
      return handled;
    }

    /**
     * Process trackball motion events.
     * <p>This method only processes trackball motion for the purpose of
     * aiming the launcher.  The trackball has no effect on the game
     * state, much like moving a mouse cursor over a screen does not
     * perform any intrinsic actions in most applications.
     * @param event - the motion event associated with the trackball.
     * @return This function returns <code>true</code> if the trackball
     * motion was processed, which notifies the caller that this method
     * handled the motion event and no other handling is necessary.
     */
    boolean doTrackballEvent(MotionEvent event) {
      boolean handled = false;

      if (mMode == stateEnum.RUNNING) {
        if (event.getAction() == MotionEvent.ACTION_MOVE) {
          if (mLocalInput.playerID == VirtualInput.PLAYER1) {
            synchronized(input1Lock) {
              mLocalInput.setTrackBallDx(event.getX() * TRACKBALL_COEFFICIENT);
            }
          }
          else {
            synchronized(input2Lock) {
              mLocalInput.setTrackBallDx(event.getX() * TRACKBALL_COEFFICIENT);
            }
          }
          handled = true;
        }
      }

      return handled;
    }

    /**
     * Fill any screen area outside the game's background image with a
     * blurred, darkened copy of that background instead of black.
     * Only the bar strips are drawn each frame; the blurred image is
     * built once per screen size.
     */
    private void drawLetterboxBars(Canvas canvas) {
      int w      = canvas.getWidth();
      int h      = canvas.getHeight();
      int left   = Math.max(0, mDisplayDX);
      int top    = Math.max(0, mDisplayDY);
      int right  = Math.min(w, (int) (mDisplayDX +
          (mDisplayScale * EXTENDED_GAMEFIELD_WIDTH)));
      int bottom = Math.min(h, (int) (mDisplayDY +
          (mDisplayScale * GAMEFIELD_HEIGHT)));
      mContentRect.set(left, top, right, bottom);
      if ((left <= 0) && (top <= 0) && (right >= w) && (bottom >= h)) {
        return; // the background already covers the whole screen
      }
      Bitmap bars = getBarsBitmap(w, h);
      if (bars == null) {
        canvas.drawRGB(0, 0, 0);
        return;
      }
      /*
       * Overlap the playfield edges by a couple of pixels; the
       * background is drawn on top, so this hides any rounding seam.
       */
      final int seam = 2;
      drawBarStrip(canvas, bars, 0, 0, w, top + seam);
      drawBarStrip(canvas, bars, 0, bottom - seam, w, h);
      drawBarStrip(canvas, bars, 0, top, left + seam, bottom);
      drawBarStrip(canvas, bars, right - seam, top, w, bottom);
    }

    private void drawBarStrip(Canvas c, Bitmap bars,
                              int l, int t, int r, int b) {
      if ((r <= l) || (b <= t) || (r <= 0) || (b <= 0)) {
        return;
      }
      mBarsRect.set(Math.max(0, l), Math.max(0, t), r, b);
      c.drawBitmap(bars, mBarsRect, mBarsRect, null);
    }

    private Bitmap getBarsBitmap(int w, int h) {
      Bitmap src = mBackgroundOrig;
      if ((src == null) || src.isRecycled()) {
        return null;
      }
      if ((mBarsBitmap != null) && (mBarsSource == src) &&
          (mBarsBitmap.getWidth() == w) && (mBarsBitmap.getHeight() == h)) {
        return mBarsBitmap;
      }
      if (mBarsBitmap != null) {
        mBarsBitmap.recycle();
        mBarsBitmap = null;
      }
      try {
        mBarsBitmap = buildBarsBitmap(src, w, h);
        mBarsSource = src;
      } catch (OutOfMemoryError oome) {
        mBarsBitmap = null;
      }
      return mBarsBitmap;
    }

    /** The blurred backdrop for the bars (shared with the menus). */
    private Bitmap buildBarsBitmap(Bitmap src, int w, int h) {
      return com.efortin.frozenbubble.Backdrop.build(src, w, h);
    }

    private void drawBackground(Canvas c) {
      Sprite.drawImage(mBackground, 0, 0, c,
                       mDisplayScale, mDisplayDX, mDisplayDY);
      if (numPlayers > 1) {
        Sprite.drawImage(mBackButton, BACK_2P_X, BACK_2P_Y, c,
                         mDisplayScale, mDisplayDX, mDisplayDY);
        Sprite.drawImage(mNextSongButton, nextSong2pX(), NEXT_SONG_2P_Y, c,
                         mDisplayScale, mDisplayDX, mDisplayDY);
      }
      else {
        Sprite.drawImage(mBackButton, BACK_1P_X, BACK_1P_Y, c,
                         mDisplayScale, mDisplayDX, mDisplayDY);
        Sprite.drawImage(mNextSongButton, NEXT_SONG_1P_X, NEXT_SONG_1P_Y, c,
                         mDisplayScale, mDisplayDX, mDisplayDY);
      }
    }

    /**
     * A faint "Best: 14 shots · 1:32 · Drew" low on the playfield, under
     * the bubbles: the best score of this Puzzle level, or of Arcade at
     * this number of colours.  Off with Options > Gameplay > Show Best
     * Score.
     */
    private void drawBestScore(Canvas canvas) {
      if ((mHighScoreManager == null) ||
          !Prefs.get(mContext)
              .getBoolean(com.efortin.frozenbubble.OptionsMenus.KEY_SHOW_BEST,
                          true)) {
        return;
      }
      int  level  = mHighScoreManager.getLevel();
      long lastId = mHighScoreManager.getLastScoreId();
      if ((level != mBestLevel) || (lastId != mBestScoreId)) {
        mBestLevel   = level;
        mBestScoreId = lastId;
        mBestText    = bestText(level);
      }
      if (mBestText == null) {
        return;
      }
      mBestPaint.setTextAlign(Paint.Align.CENTER);
      mBestPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
      mBestPaint.setTextSize((float) (BEST_TEXT_SIZE * mDisplayScale));
      mBestPaint.setColor(0xB4FFFFFF);
      mBestPaint.setShadowLayer((float) (2 * mDisplayScale), 0, 0, 0xC0102050);
      canvas.drawText(mBestText,
                      (float) ((BEST_X * mDisplayScale) + mDisplayDX),
                      (float) ((BEST_Y * mDisplayScale) + mDisplayDY),
                      mBestPaint);
    }

    /**
     * "Shots left: 5", for a Puzzle level with a shot limit; on a level
     * with a par, the live par counter instead (with the shots left in
     * it), so two lines don't stack.
     */
    private void drawShotsLeft(Canvas canvas) {
      if (FrozenBubble.arcadeGame || (mFrozenGame1 == null)) {
        return;
      }
      int left = mFrozenGame1.shotsLeft();
      int par  = currentPar();
      if (par > 0) {
        drawParCounter(canvas, par, left);
        return;
      }
      if (left < 0) {
        return;
      }
      mBestPaint.setTextAlign(Paint.Align.CENTER);
      mBestPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
      mBestPaint.setTextSize((float) ((BEST_TEXT_SIZE + 3) * mDisplayScale));
      mBestPaint.setColor((left <= 3) ? 0xFFFF8A80 : 0xFFFFE082);
      mBestPaint.setShadowLayer((float) (2 * mDisplayScale), 0, 0, 0xE0102050);
      canvas.drawText(mContext.getString(R.string.shots_left, left),
                      (float) ((BEST_X * mDisplayScale) + mDisplayDX),
                      (float) (((BEST_Y - 22) * mDisplayScale) + mDisplayDY),
                      mBestPaint);
    }

    /*
     * Par (the 3-star target) in Puzzle: a banner as the level starts,
     * then a live "Shots 6 / par 9 ★★★" above the Best line.
     */
    /** How long the start banner stays, in game steps (40 ms): 2.4 s. */
    private static final int PAR_BANNER_TIME = 60;
    /** Its fade out, in game steps (the first shot starts it at once). */
    private static final int PAR_BANNER_FADE = 12;
    /** Its centre, in game pixels. */
    private static final int PAR_BANNER_Y    = 250;
    private static final int PAR_GOLD        = 0xFFFFD34D;
    private int[]       mPars         = null;   // the current pack's
    private String      mParsPack     = null;
    private FrozenGame  mParGame      = null;   // the game it was shown for
    private int         mParBannerAge = PAR_BANNER_TIME;
    /**
     * The banner is standing in for the pause panel: the level opened
     * paused, and the next tap starts it (and closes the banner).
     */
    private volatile boolean mParBannerHeld = false;
    /**
     * The banner was held (so it has its "Tap to ..." line): it keeps
     * that size and line while it fades after the tap, instead of
     * shrinking and moving as it goes.
     */
    private boolean     mParBannerTall   = false;
    /** Its line says "Tap to continue" (resumed part way), not "play". */
    private boolean     mParBannerResume = false;
    /** A tap or fire key asked to close the start banner (input thread). */
    private volatile boolean mParBannerDismiss = false;
    /** Swallow the rest of the touch that closed the banner. */
    private boolean     mSwallowTouch    = false;

    /**
     * While a level is running with its start banner up (a new level, a
     * retry after losing, Next Level), the first tap or fire press only
     * closes the banner, as on the paused screen: it must not also fire
     * a bubble the player couldn't aim past the banner.
     * @return whether the banner takes this press.
     */
    private boolean dismissParBanner() {
      if ((mMode != stateEnum.RUNNING) || mParBannerHeld ||
          (mFrozenGame1 == null) || (mFrozenGame1.getShots() > 0) ||
          (mParBannerAge >= (PAR_BANNER_TIME - PAR_BANNER_FADE)) ||
          !parBannerShowing()) {
        return false;
      }
      mParBannerDismiss = true;
      return true;
    }
    private final Paint mParPaint     = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mParRect      = new RectF();

    /**
     * The current Puzzle level's par, as used for its stars (0: none,
     * as for a level editor's levels, the Daily Puzzle, Arcade and
     * 2 player games).
     */
    private int currentPar() {
      if (FrozenBubble.arcadeGame || mCustomLevels || (numPlayers != 1) ||
          (FrozenBubble.dailyDate != null)) {
        return 0;
      }
      String pack = com.efortin.frozenbubble.LevelPacks.current(mContext);
      // One read of the field: newGame() may clear it on another thread.
      int[] pars = mPars;
      if ((pars == null) || (pack == null) || !pack.equals(mParsPack)) {
        pars      = com.efortin.frozenbubble.LevelPacks.pars(mContext, pack);
        mPars     = pars;
        mParsPack = pack;
      }
      int level = getCurrentLevelIndex();
      return ((pars != null) && (level >= 0) && (level < pars.length))
          ? pars[level] : 0;
    }

    /**
     * A new level (or game): show the banner, unless play is already
     * under way (a game restored mid-level).
     * @return whether the game changed.
     */
    private boolean syncParGame() {
      if (mFrozenGame1 == mParGame) {
        return false;
      }
      mParGame       = mFrozenGame1;
      mParBannerHeld = false;
      mParBannerTall = false;
      mParBannerDismiss = false;
      mParBannerAge  = ((mFrozenGame1 != null) &&
                        (mFrozenGame1.getShots() == 0)) ? 0 : PAR_BANNER_TIME;
      return true;
    }

    /** Whether the banner is up (Puzzle with a par, at a level's start). */
    private boolean parBannerShowing() {
      return (mFrozenGame1 != null) && (mFrozenGame1 == mParGame) &&
             (mParBannerAge < PAR_BANNER_TIME) && (currentPar() > 0);
    }

    /**
     * While a Puzzle level with a par is paused (at its start, on
     * Continue, after Level cleared, or coming back to the app part way
     * through), the par banner replaces the pause panel, so there is
     * one screen to tap past, not two.  Called as each frame is drawn
     * (holding mSurfaceHolder).
     */
    private void holdParBannerWhilePaused() {
      syncParGame();
      if ((mMode != stateEnum.PAUSED) || mMenuDim || (numPlayers != 1) ||
          FrozenBubble.arcadeGame || (mFrozenGame1 == null) ||
          (mFrozenGame1 != mParGame) || (game1Status != gameEnum.PLAYING) ||
          (currentPar() <= 0)) {
        return;
      }
      if (!mParBannerHeld) {
        mParBannerResume = (mFrozenGame1.getShots() > 0);
      }
      mParBannerHeld = true;
      mParBannerTall = true;
      mParBannerAge  = 0;   // full strength until the tap
      if (mFrozenGame1.pausePanelShown()) {
        mFrozenGame1.resume();   // only takes the panel away
      }
    }

    /** Each game step: start the banner for a new level, age it. */
    private void tickParBanner() {
      if (syncParGame()) {
        return;
      }
      if ((mFrozenGame1 == null) || (mParBannerAge >= PAR_BANNER_TIME)) {
        return;
      }
      if (mParBannerHeld) {
        // The tap that started the level: the banner goes now.
        mParBannerHeld = false;
        mParBannerAge  = Math.max(mParBannerAge,
                                  PAR_BANNER_TIME - PAR_BANNER_FADE);
      }
      mParBannerAge++;
      if (mParBannerDismiss) {
        // Closed by a tap or fire press: fade out now.
        mParBannerDismiss = false;
        mParBannerAge = Math.max(mParBannerAge,
                                 PAR_BANNER_TIME - PAR_BANNER_FADE);
      }
      if (mFrozenGame1.getShots() > 0) {
        // The first shot: fade out now.
        mParBannerAge = Math.max(mParBannerAge,
                                 PAR_BANNER_TIME - PAR_BANNER_FADE);
      }
    }

    /**
     * "LEVEL 12 / PAR 9 / ★★★ in 9 shots or fewer" on a dark rounded
     * panel mid-board as a Puzzle level starts, fading after ~2 s.
     */
    private void drawParBanner(Canvas canvas) {
      if (!parBannerShowing()) {
        return;
      }
      int par = currentPar();
      float a = Math.min(1f, (PAR_BANNER_TIME - mParBannerAge) /
                             (float) PAR_BANNER_FADE);
      if (!mParBannerHeld) {
        a *= Math.min(1f, (mParBannerAge + 1) / 4f);   // a quick fade in
      }
      float s  = (float) mDisplayScale;
      float cx = (BEST_X * s) + mDisplayDX;
      float cy = (PAR_BANNER_Y * s) + mDisplayDY;
      boolean held = mParBannerTall;   // its size and line, until gone
      float w  = 206 * s;
      float h  = (held ? 96 : 80) * s;
      if (held) {
        cy += 8 * s;   // the panel grows downwards for "Tap to play"
      }
      Paint p  = mParPaint;
      p.setShadowLayer(0, 0, 0, 0);
      // A soft gold glow, the panel, its gold edge.
      p.setStyle(Paint.Style.FILL);
      p.setColor(PAR_GOLD);
      p.setAlpha((int) (0x30 * a));
      mParRect.set(cx - (w / 2) - (4 * s), cy - (h / 2) - (4 * s),
                   cx + (w / 2) + (4 * s), cy + (h / 2) + (4 * s));
      canvas.drawRoundRect(mParRect, 17 * s, 17 * s, p);
      mParRect.set(cx - (w / 2), cy - (h / 2), cx + (w / 2), cy + (h / 2));
      p.setColor(0xFF08183C);
      p.setAlpha((int) (0xDB * a));
      canvas.drawRoundRect(mParRect, 13 * s, 13 * s, p);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(2 * s);
      p.setColor(PAR_GOLD);
      p.setAlpha((int) (0xB3 * a));
      canvas.drawRoundRect(mParRect, 13 * s, 13 * s, p);
      p.setStyle(Paint.Style.FILL);
      p.setTextAlign(Paint.Align.CENTER);
      // LEVEL 12
      p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
      p.setTextSize(11 * s);
      p.setColor(0xFFC8E6FF);
      p.setAlpha((int) (255 * a));
      canvas.drawText(mContext.getString(R.string.par_banner_level,
                                         getCurrentLevelIndex() + 1),
                      cx, cy - (21 * s), p);
      // PAR 9
      p.setTypeface(com.efortin.frozenbubble.ArcadeSummary.titleFont(mContext));
      p.setTextSize(28 * s);
      p.setColor(PAR_GOLD);
      p.setAlpha((int) (255 * a));
      canvas.drawText(mContext.getString(R.string.par_banner_par, par),
                      cx, cy + (10 * s), p);
      // ★★★ in 9 shots or fewer
      p.setTypeface(android.graphics.Typeface.DEFAULT);
      p.setTextSize(11 * s);
      p.setTextAlign(Paint.Align.LEFT);
      // The stars still to be had (all three at the start; part way
      // through, the lost ones dimmed as on the live counter).
      int    shots  = mFrozenGame1.getShots();
      int    lit    = com.efortin.frozenbubble.LevelPacks.stars(shots, par);
      String stars  = "\u2605\u2605\u2605 ";
      String goal   = mContext.getResources().getQuantityString(
          R.plurals.par_banner_goal, par, par);
      float  starsW = p.measureText(stars);
      float  starW  = p.measureText("\u2605");
      float x = cx - ((starsW + p.measureText(goal)) / 2);
      float y = cy + (28 * s);
      for (int i = 0; i < 3; i++) {
        p.setColor((i < lit) ? PAR_GOLD : 0x59FFFFFF);
        p.setAlpha((int) (((i < lit) ? 255 : 0x59) * a));
        canvas.drawText(stars, i, i + 1, x + (i * starW), y, p);
      }
      p.setColor(0xFFF0FAFF);
      p.setAlpha((int) (255 * a));
      canvas.drawText(goal, x + starsW, y, p);
      if (held) {
        // In place of the pause panel: the tap that starts the level.
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        p.setTextSize(10 * s);
        p.setColor(0xFFC8E6FF);
        p.setAlpha((int) (0xC8 * a));
        canvas.drawText(mContext.getString(mParBannerResume
                            ? R.string.par_banner_resume
                            : R.string.par_banner_tap),
                        cx, cy + (42 * s), p);
      }
    }

    /**
     * "Shots 6 / par 9 ★★★" low on the board, above the Best line: the
     * stars this level would earn if cleared now, the lost ones dimmed
     * (past par, past par + 50%).  With a shot limit, "· 4 left" after.
     */
    private void drawParCounter(Canvas canvas, int par, int left) {
      int   shots = mFrozenGame1.getShots();
      int   lit   = com.efortin.frozenbubble.LevelPacks.stars(shots, par);
      float s     = (float) mDisplayScale;
      Paint p     = mBestPaint;
      p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
      p.setTextSize((float) ((BEST_TEXT_SIZE + 3) * mDisplayScale));
      p.setShadowLayer(2 * s, 0, 0, 0xE0102050);
      p.setTextAlign(Paint.Align.LEFT);
      String text  = mContext.getString(R.string.par_counter, shots, par) + "  ";
      String stars = "\u2605\u2605\u2605";
      String after = (left >= 0)
          ? "  \u00B7 " + mContext.getString(R.string.par_counter_left, left)
          : "";
      float wText  = p.measureText(text);
      float wStar  = p.measureText("\u2605");
      float wAfter = p.measureText(after);
      float x = (BEST_X * s) + mDisplayDX
                - ((wText + (3 * wStar) + wAfter) / 2);
      float y = ((BEST_Y - 22) * s) + mDisplayDY;
      p.setColor(0xFFF0FAFF);
      canvas.drawText(text, x, y, p);
      x += wText;
      for (int i = 0; i < 3; i++) {
        p.setColor((i < lit) ? PAR_GOLD : 0x59FFFFFF);
        canvas.drawText(stars, i, i + 1, x, y, p);
        x += wStar;
      }
      if (left >= 0) {
        p.setColor((left <= 3) ? 0xFFFF8A80 : 0xFFFFE082);
        canvas.drawText(after, x, y, p);
      }
      p.setTextAlign(Paint.Align.CENTER);
    }

    private String bestText(int level) {
      try {
        if (FrozenBubble.arcadeGame) {
          // One leaderboard for every difficulty: the top score.
          List<HighscoreDO> top = mHighScoreManager.getTopScores(1);
          if (top.isEmpty() || (top.get(0).getScore() <= 0)) {
            return null;
          }
          return mContext.getString(R.string.hs_best_arcade,
              com.efortin.frozenbubble.HighScores.points(top.get(0).getScore()),
              top.get(0).getName());
        }
        List<HighscoreDO> list = mHighScoreManager.getHighScore(level, 1);
        if (list.isEmpty()) {
          return null;
        }
        HighscoreDO best = list.get(0);
        return mContext.getString(R.string.hs_best_ingame, best.getShots(),
            com.efortin.frozenbubble.HighScores.time(best.getTime()),
            best.getName());
      } catch (RuntimeException e) {
        return null;
      }
    }

    /*
     * The Arcade score: on a wooden sign over the "1 UP" sign at the top,
     * which grows with the score (the game's own font, which has commas).
     */
    private static final int SCORE_SIGN_X     = 320;   // centre
    private static final int SCORE_SIGN_Y     = 1;
    private static final int SCORE_SIGN_H     = 30;
    private static final int SCORE_SIGN_MIN_W = 110;
    private static final int SCORE_SIGN_MAX_W = 240;   // the plank image
    private Bitmap mScorePlank = null;
    private final Paint mPlankPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect  mPlankSrc   = new Rect();
    private final RectF mPlankDst   = new RectF();

    /** "12 340": a thin space between thousands (no comma). */
    private String scoreText(long n) {
      return com.efortin.frozenbubble.HighScores.points(n);
    }

    private void drawScoreSign(Canvas canvas) {
      if ((mFrozenGame1 == null) || (mFont == null)) {
        return;
      }
      if (mScorePlank == null) {
        try {
          mScorePlank = BitmapFactory.decodeResource(mContext.getResources(),
                                                     R.drawable.score_plank_hd);
        } catch (RuntimeException | OutOfMemoryError e) {
          return;
        }
        if (mScorePlank == null) {
          return;
        }
      }
      String text = scoreText(mFrozenGame1.getShownScore());
      // A clean bold font, sized in game pixels (the old bitmap game
      // font looked fuzzy when scaled up).
      float s  = (float) mDisplayScale;
      mScoreTextPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
      mScoreTextPaint.setTextSize(SCORE_TEXT_SIZE * s);
      int tw = (int) Math.ceil(mScoreTextPaint.measureText(text) / s);
      int w  = Math.min(SCORE_SIGN_MAX_W, Math.max(SCORE_SIGN_MIN_W, tw + 28));
      // The plank's left and right halves, so its ends (and nails) show
      // at any width.
      int   pw   = mScorePlank.getWidth();
      int   ph   = mScorePlank.getHeight();
      float k    = pw / (float) SCORE_SIGN_MAX_W;   // image px per game px
      float half = w / 2f;
      float top  = (SCORE_SIGN_Y * s) + mDisplayDY;
      float bot  = top + ((ph / k) * s);
      float cx   = (SCORE_SIGN_X * s) + mDisplayDX;
      mPlankSrc.set(0, 0, (int) (half * k), ph);
      mPlankDst.set(cx - (half * s), top, cx, bot);
      canvas.drawBitmap(mScorePlank, mPlankSrc, mPlankDst, mPlankPaint);
      mPlankSrc.set(pw - (int) (half * k), 0, pw, ph);
      mPlankDst.set(cx, top, cx + (half * s), bot);
      canvas.drawBitmap(mScorePlank, mPlankSrc, mPlankDst, mPlankPaint);
      // Cream with a dark brown outline, centred on the plank.
      float baseline = top + (((SCORE_SIGN_H / 2f) + (SCORE_TEXT_SIZE * 0.36f)) * s);
      drawOutlinedText(canvas, text, cx, baseline, mScoreTextPaint,
                       0xFFFFF6E1, 0xFF46200A, 3.2f * s);
    }

    private static final float SCORE_TEXT_SIZE = 17f;   // game pixels
    private final Paint mScoreTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFxTextPaint    = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** Text with a solid outline, centred on x (baseline at y). */
    private void drawOutlinedText(Canvas canvas, String text, float x,
                                  float y, Paint paint, int fill, int outline,
                                  float outlineWidth) {
      paint.setTextAlign(Paint.Align.CENTER);
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeJoin(Paint.Join.ROUND);
      paint.setStrokeWidth(outlineWidth);
      int alpha = paint.getAlpha();
      paint.setColor(outline);
      paint.setAlpha(alpha);
      canvas.drawText(text, x, y, paint);
      paint.setStyle(Paint.Style.FILL);
      paint.setColor(fill);
      paint.setAlpha(alpha);
      canvas.drawText(text, x, y, paint);
    }

    /*
     * Ludicrous: a swap try cracks the frozen next bubble: a cold puff,
     * white crack lines and a few ice chips, gone in about a second.
     */
    private final Paint mCrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Path mCrackPath = new android.graphics.Path();
    /** The crack, in game pixels from the next bubble's centre. */
    private static final float[][] CRACK_LINES = {
      { 0, -14,  -3, -5,   4, 1,  -2, 9,   1, 16 },
      { 4, 1,  13, -3 },
      { -3, -5,  -13, -8 },
    };
    /** Ice chips flying out: start angle (degrees) and speed. */
    private static final float[][] CRACK_CHIPS = {
      { -150, 30 }, { -40, 34 }, { 20, 26 }, { 160, 24 }, { -95, 22 },
    };

    private void drawSwapDenied(Canvas canvas) {
      if ((mFrozenGame1 == null) || !mFrozenGame1.ludicrous()) {
        return;
      }
      int age = mFrozenGame1.getSwapDeniedAge();
      if (age >= FrozenGame.SWAP_DENIED_TIME) {
        return;
      }
      float t  = (age + Sprite.interpolationAlpha()) /
                 FrozenGame.SWAP_DENIED_TIME;
      float a  = Math.max(0f, 1f - t);
      float s  = (float) mDisplayScale;
      float cx = (318 * s) + mDisplayDX;   // the next bubble's centre
      float cy = (456 * s) + mDisplayDY;
      Paint p  = mCrackPaint;
      // A cold puff that grows and fades.
      p.setStyle(Paint.Style.FILL);
      p.setShader(new android.graphics.RadialGradient(cx, cy,
          Math.max(1f, (20 + (16 * t)) * s),
          new int[] { 0xFFE6F8FF, 0x0096D7FF },
          null, android.graphics.Shader.TileMode.CLAMP));
      p.setAlpha((int) (150 * a));
      canvas.drawCircle(cx, cy, (20 + (16 * t)) * s, p);
      p.setShader(null);
      // The crack: white lines, bright at first.
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
      p.setStrokeWidth(1.6f * s);
      p.setColor(0xFFFFFFFF);
      p.setAlpha((int) (255 * Math.min(1f, a * 1.5f)));
      for (float[] line : CRACK_LINES) {
        mCrackPath.reset();
        mCrackPath.moveTo(cx + (line[0] * s), cy + (line[1] * s));
        for (int i = 2; i < line.length; i += 2) {
          mCrackPath.lineTo(cx + (line[i] * s), cy + (line[i + 1] * s));
        }
        canvas.drawPath(mCrackPath, p);
      }
      // Ice chips flying out and falling.
      p.setStyle(Paint.Style.FILL);
      p.setColor(0xFFE6F7FF);
      p.setAlpha((int) (255 * a));
      for (float[] chip : CRACK_CHIPS) {
        double ang = Math.toRadians(chip[0]);
        float  d   = chip[1] * t;
        float  x   = cx + (float) (Math.cos(ang) * d * s);
        float  y   = cy + (float) ((Math.sin(ang) * d) + (30 * t * t)) * s;
        float  r   = 2.2f * s;
        canvas.drawRect(x - r, y - r, x + r, y + r, p);
      }
      p.setAlpha(255);
    }

    /** "+150" rising from cleared bubbles, and the combo flash. */
    private void drawScoreEffects(Canvas canvas) {
      if ((mFrozenGame1 == null) || (mFont == null)) {
        return;
      }
      int fxTime = FrozenGame.SCORE_FX_TIME;
      for (FrozenGame.ScorePopup p : mFrozenGame1.getScorePopups()) {
        float t     = p.age / (float) FrozenGame.POPUP_FX_TIME;
        // Solid for the first 55%, then a slow fade; it rises quickly
        // at first and then settles (ease-out), 32 game pixels in all.
        int   alpha = (int) (255 * Math.min(1f, (1f - t) / 0.45f));
        float rise  = 32f * (1f - (1f - t) * (1f - t));
        drawFxText(canvas, "+" + scoreText(p.points), p.x, p.y - rise,
                   15f, alpha, android.graphics.Typeface.DEFAULT_BOLD,
                   0xFFFFF0A0, 0xFF5A2800);
      }
      int combo = mFrozenGame1.getComboFlash();
      if (combo > 0) {
        int age   = mFrozenGame1.getComboFlashAge();
        int alpha = (int) (255 * Math.min(1f, (fxTime - age) / 8f));
        float grow = 1.25f + (0.25f * Math.max(0, 4 - age) / 4f);
        // The multiplier: x1.5, x2, x2.5, x3.
        String mult = ((combo % 2) == 0) ? ((combo + 1) / 2) + ".5"
                                         : Integer.toString((combo + 1) / 2);
        // Past x3 the multiplier stays, and the streak shows: "COMBO 8 ×3!"
        int streak = mFrozenGame1.getComboFlashStreak();
        String text = (streak > FrozenGame.COMBO_MAX)
            ? "COMBO " + streak + " ×" + mult + "!" : "COMBO ×" + mult + "!";
        drawFxText(canvas, text, SCORE_SIGN_X, 250,
                   22f * grow, alpha,
                   com.efortin.frozenbubble.ArcadeSummary.titleFont(mContext),
                   0xFFFFD23C, 0xFF782800);
      }
    }

    /**
     * Outlined text centred on (cx, cy) in game pixels, faded.
     * @param sizePx - the text size in game pixels.
     */
    private void drawFxText(Canvas canvas, String text, float cx, float cy,
                            float sizePx, int alpha,
                            android.graphics.Typeface face, int fill,
                            int outline) {
      if (alpha <= 0) {
        return;
      }
      float s = (float) mDisplayScale;
      mFxTextPaint.setTypeface(face);
      mFxTextPaint.setTextSize(sizePx * s);
      mFxTextPaint.setAlpha(Math.min(255, alpha));
      float x = (cx * s) + mDisplayDX;
      float y = (cy * s) + mDisplayDY + (sizePx * 0.36f * s);
      drawOutlinedText(canvas, text, x, y, mFxTextPaint, fill, outline,
                       Math.max(2f, sizePx * 0.16f) * s);
      mFxTextPaint.setAlpha(255);
    }

    private void drawDifficulty(Canvas canvas) {
      int y     = 433;
      int x     = 159;
      int level = mLevelManager.getLevelIndex();
      mFont.print(LevelManager.DifficultyStrings[level], x, y, canvas,
                  mDisplayScale, mDisplayDX, mDisplayDY);
    }

    private void drawLevelNumber(Canvas canvas) {
      int y = 433;
      int x;
      int level = mLevelManager.getLevelIndex() + 1;
      if (level < 10) {
        x = 185;
        mFont.paintChar(Character.forDigit(level, 10), x, y, canvas,
                        mDisplayScale, mDisplayDX, mDisplayDY);
      }
      else if (level < 100) {
        x = 178;
        x += mFont.paintChar(Character.forDigit(level / 10, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
        mFont.paintChar(Character.forDigit(level % 10, 10), x, y, canvas,
                        mDisplayScale, mDisplayDX, mDisplayDY);
      }
      else {
        x = 173;
        x += mFont.paintChar(Character.forDigit(level / 100, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
        level -= 100 * (level / 100);
        x += mFont.paintChar(Character.forDigit(level / 10, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
        mFont.paintChar(Character.forDigit(level % 10, 10), x, y, canvas,
                        mDisplayScale, mDisplayDX, mDisplayDY);
      }
    }

    /**
     * Draw the low score screen for arcade and multiplayer game modes.
     * <p>The objective of arcade and multiplayer games is endurance -
     * fire as many bubbles as possible for as long as possible.  Thus
     * the low score will exhibit the most shots fired during the
     * longest game.
     * @param canvas - the drawing canvas to display the scores on.
     * @param level - the level difficulty index.
     */
    private void drawLowScoreScreen(Canvas canvas, int level) {
      if (mHighScoreManager == null) {
        mShowScores = false;
        return;
      }

      canvas.drawRGB(0, 0, 0);
      int         x      = drawTextOffsetX();
      int         y      = 10;
      int         ysp    = 26;
      int         indent = 10;
      HighscoreDO myDO   = null;

      mFont.print("highscore for " +
                  LevelManager.DifficultyStrings[mHighScoreManager.getLevel()],
                  x, y, canvas, mDisplayScale, mDisplayDX, mDisplayDY);
      y += 1.5f * ysp;

      List<HighscoreDO> hlist = mHighScoreManager.getLowScore(level, 15);
      long lastScoreId = mHighScoreManager.getLastScoreId();
      int  i           = 1;

      for (HighscoreDO hdo : hlist) {
        String you = "";
        if (lastScoreId == hdo.getId()) {
          myDO = hdo;
          you  = "|";
        }
        // TODO: Add player name support.
        // mFont.print(you + i++ + " - " + hdo.getName().toLowerCase()
        // + " - "
        // + hdo.getShots()
        // + " - " + (hdo.getTime() / 1000)
        // + " sec", x + indent,
        // y, canvas,
        // mDisplayScale, mDisplayDX, mDisplayDY);
        mFont.print(you + i++ + " - "
          + hdo.getShots()
          + " shots - "
          + (hdo.getTime() / 1000)
          + " sec", x + indent,
          y, canvas,
          mDisplayScale, mDisplayDX, mDisplayDY);
        y += ysp;
      }

      if (myDO == null) {
        myDO = mHighScoreManager.getLastScoreDO();
        if (myDO != null) {
          mFont.print("|" + "  - "
              + myDO.getShots()
              + " shots - "
              + (myDO.getTime() / 1000)
              + " sec", x + indent,
              y, canvas,
              mDisplayScale, mDisplayDX, mDisplayDY);
        }
      }
    }

    private void drawNetworkScreen(Canvas canvas) {
      if (mNetworkManager == null) {
        mShowNetwork = false;
        return;
      }

      canvas.drawRGB(0, 0, 0);
      int x   = drawTextOffsetX();
      int y   = 20;
      int ysp = 26;

      NetworkStatus status = new NetworkStatus();
      mNetworkManager.updateNetworkStatus(status);

      if (gameLocale == FrozenBubble.LOCALE_WIFI) {
        if (status.isConnected) {
          mFont.print("wifi status: ]", x, y, canvas,
                      mDisplayScale, mDisplayDX, mDisplayDY);
          y += ysp;
        }
        else {
          mFont.print("wifi status: _", x, y, canvas,
                      mDisplayScale, mDisplayDX, mDisplayDY);
          y += ysp;
        }
      }
      else if (gameLocale == FrozenBubble.LOCALE_BLUETOOTH) {
        if (status.isConnected) {
          mFont.print("bluetooth status: ]", x, y, canvas,
                      mDisplayScale, mDisplayDX, mDisplayDY);
          y += ysp;
        }
        else {
          mFont.print("bluetooth status: _", x, y, canvas,
                      mDisplayScale, mDisplayDX, mDisplayDY);
          y += ysp;
        }
      }

      mFont.print("my address: " + status.localIpAddress, x, y, canvas,
          mDisplayScale, mDisplayDX, mDisplayDY);
      y += ysp;

      mFont.print("connect to: " + status.remoteIpAddress, x, y, canvas,
          mDisplayScale, mDisplayDX, mDisplayDY);
      y += ysp;

      if (status.playerJoined) {
        mFont.print("waiting for player " + status.remotePlayerId + "...|",
                    x, y, canvas, mDisplayScale, mDisplayDX, mDisplayDY);
        y += ysp;
      }
      else {
        mFont.print("waiting for player " + status.remotePlayerId + "...",
                    x, y, canvas, mDisplayScale, mDisplayDX, mDisplayDY);
        return;
      }

      /*
       * Both phones must run the same version of Frozen Bubble HD (the
       * rules have changed since the original): show both, and stop
       * here if they differ.
       */
      mFont.print("this phone: hd " + BuildConfig.VERSION_NAME.toLowerCase(),
                  x, y, canvas, mDisplayScale, mDisplayDX, mDisplayDY);
      y += ysp;
      if (!status.versionKnown) {
        return;
      }
      mFont.print("other phone: " + (((status.remoteVersion == null) ||
                                       status.remoteVersion.isEmpty())
                                     ? "older version"
                                     : "hd " + status.remoteVersion),
                  x, y, canvas, mDisplayScale, mDisplayDX, mDisplayDY);
      y += ysp;
      if (!status.versionsMatch) {
        mFont.print("need the same version!", x, y, canvas,
                    mDisplayScale, mDisplayDX, mDisplayDY);
        y += ysp;
        mFont.print("update both phones.", x, y, canvas,
                    mDisplayScale, mDisplayDX, mDisplayDY);
        return;
      }

      if (status.localPlayerId == VirtualInput.PLAYER2) {
        if (status.gotPrefsData || status.readyToPlay) {
          mFont.print("getting preferences...|", x, y, canvas,
                      mDisplayScale, mDisplayDX, mDisplayDY);
          y += ysp;
        }
        else {
          mFont.print("getting preferences...", x, y, canvas,
                      mDisplayScale, mDisplayDX, mDisplayDY);
          return;
        }
      }

      if (status.gotFieldData || status.readyToPlay) {
        mFont.print("getting data...|", x, y, canvas,
                    mDisplayScale, mDisplayDX, mDisplayDY);
        y += ysp;
      }
      else {
        mFont.print("getting data...", x, y, canvas,
                    mDisplayScale, mDisplayDX, mDisplayDY);
        return;
      }

      if (status.readyToPlay) {
        mFont.print("waiting for game start...|", x, y, canvas,
                    mDisplayScale, mDisplayDX, mDisplayDY);
        y += ysp;
      }
      else {
        mFont.print("waiting for game start...", x, y, canvas,
                    mDisplayScale, mDisplayDX, mDisplayDY);
        return;
      }

      mFont.print("tap to begin playing!", x, y, canvas,
                  mDisplayScale, mDisplayDX, mDisplayDY);
    }

    /**
     * Obtain the horizontal offset to approximately center a line of
     * 20 characters in the screen for the current device orientation.
     * @return The horizontal offset.
     */
    private int drawTextOffsetX() {
      int x           = (int) (GAMEFIELD_WIDTH * 0.55f);
      int orientation = getScreenOrientation();

      if (numPlayers == 2) {
        if ((orientation == ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT) ||
            (orientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)) {
          if (mLocalInput.playerID == VirtualInput.PLAYER2) {
            x = (int) -((float) mDisplayDX / mDisplayScale) + 5;
          }
          else {
            x = mDisplayDX + 5;
          }
        }
      }

      return x;
    }

    private void drawWinTotals(Canvas canvas) {
      int y = 433;
      int x = GAMEFIELD_WIDTH - 40;
      int gamesWon1 = numPlayer1GamesWon;
      int gamesWon2 = numPlayer2GamesWon;

      if (numPlayer1GamesWon < 10) {
        x += 12;
        x += mFont.paintChar(Character.forDigit(gamesWon1, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
      }
      else if (numPlayer1GamesWon < 100) {
        x += 5;
        x += mFont.paintChar(Character.forDigit(gamesWon1 / 10, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
        x += mFont.paintChar(Character.forDigit(gamesWon1 % 10, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
      }
      else {
        x += mFont.paintChar(Character.forDigit(gamesWon1 / 100, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
        gamesWon1 -= 100 * (gamesWon1 / 100);
        x += mFont.paintChar(Character.forDigit(gamesWon1 / 10, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
        x += mFont.paintChar(Character.forDigit(gamesWon1 % 10, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
      }
      x += 7;
      x += mFont.paintChar('-', x, y, canvas,
                           mDisplayScale, mDisplayDX, mDisplayDY);
      x += 7;
      if (numPlayer2GamesWon < 10) {
        x += mFont.paintChar(Character.forDigit(gamesWon2, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
      }
      else if (numPlayer2GamesWon < 100) {
        x += mFont.paintChar(Character.forDigit(gamesWon2 / 10, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
        x += mFont.paintChar(Character.forDigit(gamesWon2 % 10, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
      }
      else {
        x += mFont.paintChar(Character.forDigit(gamesWon2 / 100, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
        gamesWon1 -= 100 * (gamesWon2 / 100);
        x += mFont.paintChar(Character.forDigit(gamesWon2 / 10, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
        x += mFont.paintChar(Character.forDigit(gamesWon2 % 10, 10), x, y, canvas,
                             mDisplayScale, mDisplayDX, mDisplayDY);
      }
    }

    public boolean gameInProgress() {
      return !mShowNetwork;
    }

    /** Pause at the end of an Arcade game, without the pause panel. */
    private void pauseForGameOver() {
      synchronized(mSurfaceHolder) {
        if (mMode == stateEnum.RUNNING) {
          setState(stateEnum.PAUSED);
          if (mHighScoreManager != null) {
            mHighScoreManager.pauseLevel();
          }
        }
      }
      if (mGameListener != null) {
        mGameListener.onGameEvent(eventEnum.GAME_PAUSED);
      }
    }

    /** Play a game sound (if sound effects are on). */
    public void playSound(String id, int resId) {
      if (mSoundManager != null) {
        mSoundManager.playSound(id, resId);
      }
    }

    /**
     * Count a 2 player round in the stats, from the local player's side
     * (player 1 in a game on one phone).
     */
    private void countRound(boolean player1Won) {
      boolean localIsPlayer1 = (mNetworkManager == null) ||
                               (mLocalInput.playerID == VirtualInput.PLAYER1);
      boolean won = (player1Won == localIsPlayer1);
      if (mNetworkManager != null) {
        Stats.add(won ? Stats.NET_WON : Stats.NET_LOST, 1);
      }
      else if (mRemoteInput.isCPU) {
        Stats.add(won ? Stats.CPU_WON : Stats.CPU_LOST, 1);
      }
      else {
        Stats.add(won ? Stats.LOCAL_WON : Stats.LOCAL_LOST, 1);
      }
      Stats.save();
    }

    /** Play the pack again from level 1 (after "Pack Complete!"). */
    /** Playing levels from a level editor (not a pack). */
    private boolean mCustomLevels = false;

    /** A Puzzle level just won, for its stars and stats. */
    public volatile com.efortin.frozenbubble.LevelResult lastLevelResult = null;
    /** Whether that level was the pack's last. */
    public volatile boolean lastLevelWasPackEnd = false;

    /**
     * The Puzzle level just won (still the current one): its shots,
     * time, par, stars and best score.
     */
    private com.efortin.frozenbubble.LevelResult levelResult() {
      int  level = getCurrentLevelIndex();
      int  shots = mFrozenGame1.nbBubbles;
      long time  = 0;
      int  best  = shots;
      boolean newBest = false;
      if (mHighScoreManager != null) {
        HighscoreDO mine = mHighScoreManager.getLastScoreDO();
        if ((mine != null) && (mine.getLevel() == level)) {
          time = mine.getTime();
        }
        try {
          List<HighscoreDO> top = mHighScoreManager.getHighScore(level, 2);
          if (!top.isEmpty()) {
            best = top.get(0).getShots();
            // Better than every earlier clear (not the first clear).
            newBest = (top.size() > 1) &&
                (top.get(0).getId() == mHighScoreManager.getLastScoreId()) &&
                (top.get(1).getShots() > shots);
          }
        } catch (RuntimeException e) {
          // No scores to compare with.
        }
      }
      // A level editor's levels have no par (the pack's would be wrong).
      int par = 0;
      if (!mCustomLevels) {
        String pack = com.efortin.frozenbubble.LevelPacks.current(mContext);
        int[]  pars = com.efortin.frozenbubble.LevelPacks.pars(mContext, pack);
        par = (level < pars.length) ? pars[level] : 0;
      }
      return new com.efortin.frozenbubble.LevelResult(level, shots, time,
                                                      par, best, newBest);
    }

    public void playPackAgain() {
      synchronized(mSurfaceHolder) {
        setState(stateEnum.RUNNING);
      }
      if (mGameListener != null) {
        mGameListener.onGameEvent(eventEnum.GAME_START);
      }
    }

    /** Start another Arcade game (after the end-of-game summary). */
    public void playArcadeAgain() {
      synchronized(mSurfaceHolder) {
        nextLevel();
        setState(stateEnum.RUNNING);
      }
      if (mGameListener != null) {
        mGameListener.onGameEvent(eventEnum.GAME_START);
      }
    }

    /**
     * The finished Arcade game, for the summary: score, popped,
     * dropped, bestCombo, shots, time (ms), difficulty, and rank (1-10
     * on the leaderboard, or 0).
     */
    public Bundle arcadeSummary() {
      Bundle b = new Bundle();
      if (mFrozenGame1 == null) {
        return b;
      }
      b.putLong("score",      mFrozenGame1.getScore());
      b.putInt ("popped",     mFrozenGame1.getTotalPopped());
      b.putInt ("dropped",    mFrozenGame1.getTotalDropped());
      b.putInt ("bestCombo",  mFrozenGame1.getBestCombo());
      b.putInt ("streak",     mFrozenGame1.getLongestStreak());
      b.putInt ("shots",      mFrozenGame1.getShots());
      b.putInt ("difficulty", mLevelManager.getLevelIndex());
      int rank = 0;
      if (mHighScoreManager != null) {
        HighscoreDO mine = mHighScoreManager.getLastScoreDO();
        if (mine != null) {
          b.putLong("time", mine.getTime());
        }
        long id = mHighScoreManager.getLastScoreId();
        try {
          List<HighscoreDO> top = mHighScoreManager.getTopScores(10);
          for (int i = 0; i < top.size(); i++) {
            if (top.get(i).getId() == id) {
              rank = i + 1;
              break;
            }
          }
        } catch (RuntimeException e) {
          // No rank.
        }
      }
      b.putInt("rank", rank);
      return b;
    }

    public int getCurrentLevelIndex() {
      return mLevelManager.getLevelIndex();
    }

    private int getScreenOrientation() {
      return FrozenBubble.getScreenOrientation((Activity) mContext);
    }

    /**
     * <p>Determine if the input came from the remote player.  The
     * last attached gamepad always belongs to the remote player.
     * @param msg - the <code>KeyEvent</code> from which to obtain the
     * input device ID.
     * @return <code>true</code> if this input came from the remote
     * player.
     */
    private boolean isRemoteInput(int deviceId) {
      boolean remoteInputFound = false;
      /*
       * If this is a local 2 player game, check if this input came from
       * a connected gamepad for the remote player.
       *
       * Local 2 player games can only be played by having one or more
       * attached gamepads.
       *
       * NOTE: The InputDevice SOURCE_GAMEPAD input type was added in
       * API 12.  It is a derivative of the input source class
       * SOURCE_CLASS_BUTTON.
       */
      if ((numPlayers == 2) &&
          (gameLocale == FrozenBubble.LOCALE_LOCAL) &&
          !mRemoteInput.isCPU) {
        int[] deviceIds     = InputDevice.getDeviceIds();
        int   lastGamepadId = 0;
        int   numGamepads   = 0;
        for (int id : deviceIds) {
          InputDevice device = InputDevice.getDevice(id);
          if (((device.getSources() & InputDevice.SOURCE_GAMEPAD) ==
              InputDevice.SOURCE_GAMEPAD) ||
              ((device.getSources() & InputDevice.SOURCE_JOYSTICK) ==
              InputDevice.SOURCE_JOYSTICK)) {
            lastGamepadId = device.getId();
            numGamepads++;
          }
        }

        if ((numGamepads > 0) && (deviceId == lastGamepadId)) {
          remoteInputFound = true;
        }
      }

      return remoteInputFound;
    }

    private BmpWrap NewBmpWrap() {
      int new_img_id = mImageList.size();
      BmpWrap new_img = new BmpWrap(new_img_id);
      mImageList.addElement(new_img);
      return new_img;
    }

    /**
     * Start a new game.
     * @param firstLevel if <code>true</code>, start a new game in
     * puzzle mode beginning at the first level. 
     */
    public void newGame(boolean firstLevel) {
      game1Status  = gameEnum.PLAYING;
      levelStarted = true;
      mPars        = null;   // re-read: a pack's pars can change

      synchronized(mSurfaceHolder) {
        if (numPlayers > 1) {
          malusBar1 = new MalusBar(GameView.GAMEFIELD_WIDTH - 164, 40,
                                   mBanana, mTomato);
          malusBar2 = new MalusBar(GameView.GAMEFIELD_WIDTH + 134, 40,
                                   mBanana, mTomato);
        }
        else {
          malusBar1 = null;
          malusBar2 = null;
          if (!FrozenBubble.arcadeGame && firstLevel && (numPlayers == 1)) {
            mLevelManager.goToFirstLevel();
          }
        }

        mImagesReady = false;
        mPlayer1.setGameRef(null);
        mFrozenGame1 = new FrozenGame(mBubbles, mBubblesBlind,
                                      mFrozenBubbles, mTargetedBubbles,
                                      mBubbleBlink, mGameWon, mGameLost,
                                      mGamePaused, mHurry,
                                      mPauseButton, mPlayButton, mPenguins,
                                      mCompressorHead, mCompressor,
                                      malusBar2, mLauncher,
                                      mSoundManager, mLevelManager,
                                      mHighScoreManager, mNetworkManager,
                                      mPlayer1);
        mPlayer1.setGameRef(mFrozenGame1);

        if (numPlayers > 1) {
          mPlayer2.setGameRef(null);
          mFrozenGame2 = new FrozenGame(mBubbles, mBubblesBlind,
                                        mFrozenBubbles, mTargetedBubbles,
                                        mBubbleBlink, mGameWon, mGameLost,
                                        mGamePaused, mHurry,
                                        null, null, mPenguins2,
                                        mCompressorHead, mCompressor,
                                        malusBar1, mLauncher,
                                        mSoundManager, mLevelManager,
                                        null, mNetworkManager,
                                        mPlayer2);
          mPlayer2.setGameRef(mFrozenGame2);

          if (mNetworkManager != null) {
            mNetworkManager.newGame();
            mShowNetwork = true;
          }
        }

        mImagesReady = true;
      }

      if (mHighScoreManager != null) {
        mHighScoreManager.startLevel(mLevelManager.getLevelIndex());
      }

      startOpponent();
    }

    private void nextLevel() {
      mLevelManager.goToNextLevel();
      newGame(false);
    }

    public void pause() {
      Stats.save();
      synchronized(mSurfaceHolder) {
        if (mMode == stateEnum.RUNNING) {
          setState(stateEnum.PAUSED);

          if (mGameListener != null)
            mGameListener.onGameEvent(eventEnum.GAME_PAUSED);
          if (mFrozenGame1 != null)
            mFrozenGame1.pause();
          if (mFrozenGame2 != null)
            mFrozenGame2.pause();
          if (mHighScoreManager != null)
            mHighScoreManager.pauseLevel();
        }
      }
    }

    public void pauseButtonPressed(boolean pauseKeyPressed) {
      if (mFrozenGame1 != null) {
        mFrozenGame1.pauseButtonPressed(pauseKeyPressed);
      }
    }

    private void resizeBitmaps() {
      //Log.i("frozen-bubble", "resizeBitmaps()");
      Sprite.setBitmapScale(mDrawScaled ? mDisplayScale : 1.0);
      markHdBubbleBitmaps(); // Everything is loaded by now.
      scaleFrom(mBackButton, mBackButtonOrig);
      scaleFrom(mNextSongButton, mNextSongButtonOrig);
      scaleFrom(mBackground, mBackgroundOrig);
      for (int i = 0; i < mBubblesOrig.length; i++) {
        scaleFrom(mBubbles[i], mBubblesOrig[i]);
      }
      for (int i = 0; i < mBubblesBlind.length; i++) {
        scaleFrom(mBubblesBlind[i], mBubblesBlindOrig[i]);
      }
      for (int i = 0; i < mFrozenBubbles.length; i++) {
        scaleFrom(mFrozenBubbles[i], mFrozenBubblesOrig[i]);
      }
      for (int i = 0; i < mTargetedBubbles.length; i++) {
        scaleFrom(mTargetedBubbles[i], mTargetedBubblesOrig[i]);
      }
      scaleFrom(mBubbleBlink, mBubbleBlinkOrig);
      scaleFrom(mGameWon, mGameWonOrig);
      scaleFrom(mGameLost, mGameLostOrig);
      scaleFrom(mGamePaused, mGamePausedOrig);
      scaleFrom(mHurry, mHurryOrig);
      if ((mPauseButton != null) && (mPauseButtonOrig != null)) {
        scaleFrom(mPauseButton, mPauseButtonOrig);
      }
      if ((mPlayButton != null) && (mPlayButtonOrig != null)) {
        scaleFrom(mPlayButton, mPlayButtonOrig);
      }
      scaleFrom(mPenguins, mPenguinsOrig);
      if ((mPenguins2 != null) && (mPenguins2Orig != null)) {
        scaleFrom(mPenguins2, mPenguins2Orig);
      }
      scaleFrom(mCompressorHead, mCompressorHeadOrig);
      scaleFrom(mCompressor, mCompressorOrig);
      scaleFrom(mLife, mLifeOrig);
      scaleFrom(mFontImage, mFontImageOrig);
      if ((mBanana != null) && (mBananaOrig != null)) {
        scaleFrom(mBanana, mBananaOrig);
      }
      if ((mTomato != null) && (mTomatoOrig != null)) {
        scaleFrom(mTomato, mTomatoOrig);
      }
      //Log.i("frozen-bubble", "resizeBitmaps done.");
      mImagesReady = true;
    }

    /**
     * Restores game state from the indicated Bundle. Typically called
     * when the Activity is being restored after having been previously
     * destroyed.
     * @param savedState - Bundle containing the game state.
     */
    public void restoreState(Bundle map) {
      if (map != null) {
        synchronized(mSurfaceHolder) {
          setState(stateEnum.PAUSED);
          if (mFrozenGame1 != null) {
            mFrozenGame1.restoreState(map, mImageList);
          }
          if (numPlayers > 1) {
            numPlayer1GamesWon = map.getInt("numPlayer1GamesWon", 0);
            numPlayer2GamesWon = map.getInt("numPlayer2GamesWon", 0);
            if (mFrozenGame2 != null) {
              mFrozenGame2.restoreState(map, mImageList);
              startOpponent();
            }
          }
          if (mLevelManager != null) {
            mLevelManager.restoreState(map);
          }
          if (mHighScoreManager != null) {
            mHighScoreManager.restoreState(map);
          }
        }
      }
    }

    public void resumeGame() {
      synchronized(mSurfaceHolder) {
        if (mMode == stateEnum.RUNNING) {
          if (mFrozenGame1 != null) {
            mFrozenGame1.resume();
          }
          if ((numPlayers > 1) && (mFrozenGame2 != null)) {
            mFrozenGame2.resume();
          }
          if (mHighScoreManager != null) {
            mHighScoreManager.resumeLevel();
          }
        }
      }
    }

    @Override
    public void run() {
      final long tickNs    = FRAME_DELAY * 1000000L;
      long       nextFrame = System.nanoTime();
      long       nextTick  = nextFrame;
      long       nextRefreshCheck = nextFrame;
      while (mRun) {
        /*
         * The game logic always runs in fixed 40 ms steps ("ticks"), so
         * gameplay is identical either way.
         *
         * CPU path: one tick and one frame every 40 ms.
         *
         * GPU path: frames are drawn at the screen's refresh rate, and
         * each frame runs however many ticks are due, then draws every
         * sprite part of the way between its previous and current
         * position.  This shows motion one tick late (40 ms), in
         * exchange for smooth movement on 60-120 Hz screens.
         *
         * Either way, frames are scheduled on a monotonic clock exactly
         * one period apart; after a stall (or the app being in the
         * background) the schedule resyncs instead of rushing.
         */
        boolean smooth = mDrawScaled;
        if (smooth && ((System.nanoTime() - nextRefreshCheck) >= 0)) {
          updateFramePeriod();
          nextRefreshCheck = System.nanoTime() + 1000000000L;
        }
        long frameNs = smooth ? mFrameNs : tickNs;
        long wait = nextFrame - System.nanoTime();
        if (wait > 0) try {
          sleep(wait / 1000000L, (int)(wait % 1000000L));
        } catch (InterruptedException e) {}
        nextFrame += frameNs;
        long now = System.nanoTime();
        if ((now - nextFrame) > frameNs) {
          nextFrame = now;
        }
        int   ticks;
        float alpha;
        if (smooth) {
          ticks = 0;
          while (((now - nextTick) >= 0) && (ticks < MAX_TICKS_PER_FRAME)) {
            ticks++;
            nextTick += tickNs;
          }
          if ((now - nextTick) >= 0) {
            nextTick = now + tickNs; // Too far behind: resync.
          }
          // Fraction of the current tick that has elapsed.
          alpha = 1f - ((float)(nextTick - now) / tickNs);
        }
        else {
          ticks    = 1;
          alpha    = 1f;
          nextTick = now + tickNs;
        }
        Canvas c = null;
        try {
          if (surfaceOK()) {
            c = lockFrameCanvas();
            if (c != null) {
              synchronized(mSurfaceHolder) {
                if (mRun) {
                  for (int tick = 0; tick < ticks; tick++) {
                    monitorRemotePlayer();
                    if (mMode == stateEnum.RUNNING) {
                      if (mModeWas != stateEnum.RUNNING) {
                        if (mGameListener != null) {
                          mGameListener.onGameEvent(eventEnum.GAME_RESUME);
                        }
                        mModeWas = stateEnum.RUNNING;
                        resumeGame();
                      }
                      tickGameSprites();
                      updateGameState();
                      Stats.add(Stats.TIME_MS, FRAME_DELAY);
                    }
                  }
                  /*
                   * Only interpolate while the game is running; any
                   * other screen shows sprites where they are.
                   */
                  Sprite.setInterpolation(
                      (smooth && (mMode == stateEnum.RUNNING)) ? alpha : 1f);
                  if (mMode == stateEnum.PAUSED) {
                    if (mNetworkManager != null) {
                      if (mShowNetwork) {
                        drawNetworkScreen(c);
                      }
                      else {
                        doDraw(c);
                      }
                    }
                    else if ((mHighScoreManager != null) && mShowScores) {
                      // Only 2 player games still show a score screen
                      // between rounds (Puzzle goes straight on, Arcade
                      // shows its summary).
                      drawLowScoreScreen(c, mHighScoreManager.getLevel());
                    }
                    else {
                      doDraw(c);
                    }
                  }
                  else {
                    doDraw(c);
                  }
                }
              }
            }
          }
        } finally {
          /*
           * Do this in a finally so that if an exception is thrown
           * during the above, we don't leave the Surface in an
           * inconsistent state.
           */
          if (c != null) {
            try {
              mSurfaceHolder.unlockCanvasAndPost(c);
            } catch (IllegalStateException ise) {
              /*
               * Surface has already been released.
               */
            }
          }
        }
      }
    }

    /**
     * Dump game state to the provided Bundle. Typically called when the
     * Activity is being suspended.
     * @return Bundle with this view's state
     */
    public Bundle saveState(Bundle map) {
      synchronized(mSurfaceHolder) {
        if (map != null) {
          if (mFrozenGame1 != null) {
            mFrozenGame1.saveState(map);
          }
          if (numPlayers > 1) {
            map.putInt("numPlayers", 2);
            map.putInt("numPlayer1GamesWon", numPlayer1GamesWon);
            map.putInt("numPlayer2GamesWon", numPlayer2GamesWon);
            if (mFrozenGame2 != null) {
              mFrozenGame2.saveState(map);
            }
          }
          else {
            map.putInt("numPlayers", 1);
          }
          if (mLevelManager != null) {
            mLevelManager.saveState(map);
          }
          if (mHighScoreManager != null) {
            mHighScoreManager.saveState(map);
          }
        }
      }
      return map;
    }

    private void markHdBubbleBitmaps() {
      mHdBitmaps.clear();
      if (!mUseHdArt) {
        return; // Original art: nothing to scale down.
      }
      mHdBitmaps.addAll(mHdLoaded);
      for (Bitmap[] set : new Bitmap[][] { mBubblesOrig, mBubblesBlindOrig,
                                           mFrozenBubblesOrig,
                                           mTargetedBubblesOrig }) {
        if (set == null) {
          continue;
        }
        for (Bitmap b : set) {
          if (b != null) {
            mHdBitmaps.add(b);
          }
        }
      }
      if (mBubbleBlinkOrig != null) {
        mHdBitmaps.add(mBubbleBlinkOrig);
      }
      // HD UI art: round buttons and the multiplayer attack markers.
      for (Bitmap b : new Bitmap[] { mBackButtonOrig, mNextSongButtonOrig,
                                     mPauseButtonOrig, mPlayButtonOrig,
                                     mBananaOrig, mTomatoOrig }) {
        if (b != null) {
          mHdBitmaps.add(b);
        }
      }
    }

    private void scaleFrom(BmpWrap image, Bitmap bmp) {
      if ((image.bmp != null) && (image.bmp != bmp)) {
        image.bmp.recycle();
      }
      float asset = mHdBitmaps.contains(bmp) ? HD_ASSET_SCALE : 1f;

      if (mDrawScaled ||
          ((asset == 1f) &&
           (mDisplayScale > 0.99999) && (mDisplayScale < 1.00001))) {
        // GPU path: keep the original; it is scaled while drawing.
        image.bmp        = bmp;
        image.assetScale = asset;
        return;
      }

      // CPU path: pre-scale to the screen (from the HD art when present,
      // which is sharper than enlarging the small original).
      int dstWidth  = Math.max(1, (int)(bmp.getWidth()  * mDisplayScale / asset));
      int dstHeight = Math.max(1, (int)(bmp.getHeight() * mDisplayScale / asset));
      image.bmp        = Bitmap.createScaledBitmap(bmp, dstWidth, dstHeight, true);
      image.assetScale = 1f;
    }

    /**
     * Set the player action for a remote player - as in a person playing
     * via a client device over a network.
     * @param newAction - the object containing the remote input info.
     */
    public void setPlayerAction(PlayerAction newAction) {
      VirtualInput playerRef;
      FrozenGame   gameRef;

      if (newAction.playerID == VirtualInput.PLAYER1) {
        playerRef = mPlayer1;
      }
      else if (newAction.playerID == VirtualInput.PLAYER2) {
        playerRef = mPlayer2;
      }
      else {
        return;
      }

      if (playerRef.mGameRef != null) {
        gameRef = playerRef.mGameRef;
      }
      else {
        return;
      }

      if (mGameThread != null)
        mGameThread.updateStateOnEvent(null);

      synchronized(mSurfaceHolder) {
        /*
         * Set the launcher bubble colors.
         */
        if ((newAction.launchBubbleColor  > -1) &&
            (newAction.launchBubbleColor  <  8) &&
            (newAction.nextBubbleColor    > -1) &&
            (newAction.nextBubbleColor    <  8) &&
            (newAction.newNextBubbleColor > -1) &&
            (newAction.newNextBubbleColor <  8)) {
          gameRef.setLaunchBubbleColors(newAction.launchBubbleColor,
                                        newAction.nextBubbleColor,
                                        newAction.newNextBubbleColor);
        }

        /*
         * Set the launcher aim position.
         */
        gameRef.setPosition(newAction.aimPosition);

        /*
         * Process a compressor lower request.
         */
        if (newAction.compress) {
          gameRef.lowerCompressor(true);
        }

        /*
         * Process a bubble launch request.
         */
        if (newAction.launchBubble) {
          playerRef.setAction(KeyEvent.KEYCODE_DPAD_UP, true);
        }

        /*
         * Process a bubble swap request.
         */
        if (newAction.swapBubble) {
          playerRef.setAction(KeyEvent.KEYCODE_DPAD_DOWN, false);
        }

        /*
         * Process a pause/play button toggle request.
         */
        if (newAction.keyCode == (byte) KeyEvent.KEYCODE_P) {
          if (mGameThread != null) {
            mGameThread.toggleKeyPress(KeyEvent.KEYCODE_P, true, false);
          }
        }

        /*
         * Set the current value of the attack bar.
         */
        if (newAction.attackBarBubbles > -1) {
          gameRef.malusBar.setAttackBubbles(newAction.attackBarBubbles,
                                            newAction.attackBubbles);
        }
      }
    }

    public void setPosition(double value) {
      if (mLocalInput.mGameRef != null) {
        mLocalInput.mGameRef.setPosition(value);
      }
    }

    public void setRunning(boolean b) {
      mRun = b;
    }

    /**
     * Stop the game loop and wait briefly for it to finish its current
     * frame, so nothing is drawn with the bitmaps cleanUp() releases.
     * Must not be called from the game thread itself.
     */
    public void stopAndWait() {
      mRun = false;
      if (Thread.currentThread() == this) {
        return;
      }
      interrupt();
      try {
        join(1000);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }

    public void setState(stateEnum newMode) {
      synchronized(mSurfaceHolder) {
        /*
         * Only update the previous mode storage if the new mode is
         * different from the current mode, in case the same mode is
         * being set multiple times.
         *
         * The transition from state to state must be preserved in case
         * a separate execution thread that checks for state transitions
         * does not get a chance to run between calls to this method.
         */
        if (newMode != mMode)
          mModeWas = mMode;

        mMode = newMode;
        if (newMode != stateEnum.PAUSED)
          mMenuDim = false;
      }
    }

    /*
     * Darken the game behind the in-game menus.  Set by the activity
     * while a menu is open; cleared when the game leaves the pause.
     */
    private volatile boolean mMenuDim = false;
    private static final int MENU_DIM_COLOR = 0xA6000000; // 65% black

    public void setMenuDim(boolean on) {
      mMenuDim = on;
    }

    public void setSurfaceOK(boolean ok) {
      synchronized(mSurfaceHolder) {
        mSurfaceOK = ok;
      }
    }

    /**
     * Choose GPU or CPU drawing for a newly created surface.
     * @param preferHardware - use the GPU when the device supports it.
     */
    public void setRenderMode(boolean preferHardware) {
      synchronized(mSurfaceHolder) {
        mPreferHardware = preferHardware;
        mHardwareUsed   = false;
        mHardwareFailed = false;
        boolean drawScaled = preferHardware &&
            (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O);
        Sprite.setInterpolation(1f);
        if (drawScaled != mDrawScaled) {
          mDrawScaled = drawScaled;
          if (mDisplayScale > 0) {
            resizeBitmaps(); // Mode changed: rescale before the next frame.
          }
        }
      }
    }

    /** @return <code>true</code> when drawing smoothly on the GPU. */
    public boolean isSmooth() {
      return mDrawScaled;
    }

    /**
     * Pace GPU frames to the screen's current refresh rate (it can
     * change, e.g. when the system switches between 60 and 120 Hz).
     */
    private void updateFramePeriod() {
      android.view.Display display = getDisplay();
      float hz = (display != null) ? display.getRefreshRate() : 60f;
      if ((hz < 30f) || (hz > 240f)) {
        hz = 60f;
      }
      mFrameNs = (long)(1000000000L / hz);
    }

    /** @return true while a score screen is shown (the level is over). */
    public boolean showingScores() {
      return mShowScores;
    }

    public int gameToViewY(double gameY) {
      return (int) (mDisplayDY + (gameY * mDisplayScale));
    }

    /**
     * @return where the next song button goes in a 2 player game: over
     * the local player's penguin badge.
     */
    /**
     * Whether a touch is on the local player's sign at the top ("1 UP",
     * "2 UP", or the Arcade score sign).  Not in a local 2 player game,
     * where two people share the phone and the sign isn't one player's.
     */
    private boolean isOnSwapSign(double x, double y) {
      if (y > SIGN_TOUCH_MAX_Y) {
        return false;
      }
      if (numPlayers > 1) {
        if ((gameLocale == FrozenBubble.LOCALE_LOCAL) && !mRemoteInput.isCPU) {
          return false;
        }
        int signX = (mLocalInput.playerID == VirtualInput.PLAYER2) ?
            SIGN_TOUCH_2P_P2_X : SIGN_TOUCH_2P_P1_X;
        return Math.abs(x - signX) <= SIGN_TOUCH_X_THRESHOLD;
      }
      double reach = FrozenBubble.arcadeGame ? SIGN_TOUCH_ARCADE_X_THRESHOLD
                                : SIGN_TOUCH_X_THRESHOLD;
      return Math.abs(x - SIGN_TOUCH_1P_X) <= reach;
    }

    private int nextSong2pX() {
      return (mLocalInput.playerID == VirtualInput.PLAYER2) ?
          NEXT_SONG_2P_P2_X : NEXT_SONG_2P_P1_X;
    }

    /** Start of a logic step for each game's sprites. */
    private void tickGameSprites() {
      tickParBanner();
      if (mFrozenGame1 != null) {
        mFrozenGame1.tickSprites();
        mFrozenGame1.tickEffects();
      }
      if (mFrozenGame2 != null) {
        mFrozenGame2.tickSprites();
        mFrozenGame2.tickEffects();
      }
      Effects.tickShake();
    }

    /**
     * Lock the surface for drawing the next frame, on the GPU when
     * possible.
     * @return the canvas, or <code>null</code> to skip this frame.
     */
    private Canvas lockFrameCanvas() {
      if (mPreferHardware && !mHardwareFailed &&
          (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O)) {
        try {
          Canvas c = mSurfaceHolder.lockHardwareCanvas();
          mHardwareUsed = true;
          return c;
        } catch (RuntimeException e) {
          if (mHardwareUsed) {
            return null; // Transient failure; try again next frame.
          }
          mHardwareFailed = true; // Never worked here: use the CPU.
          synchronized(mSurfaceHolder) {
            if (mDrawScaled) {
              // Go back to pre-scaled bitmaps and 25 fps for the CPU.
              mDrawScaled = false;
              Sprite.setInterpolation(1f);
              if (mDisplayScale > 0) {
                resizeBitmaps();
              }
            }
          }
        }
      }
      return mSurfaceHolder.lockCanvas(null);
    }

    public void setSurfaceSize(int width, int height) {
      float newHeight    = height;
      float newWidth     = width;
      float gameHeight   = GAMEFIELD_HEIGHT;
      float gameWidth    = GAMEFIELD_WIDTH;
      float extGameWidth = EXTENDED_GAMEFIELD_WIDTH;
      synchronized(mSurfaceHolder) {
        if ((newWidth / newHeight) >= (gameWidth / gameHeight)) {
          mDisplayScale = (1.0 * newHeight) / gameHeight;
          mDisplayDX    = (int)((newWidth - (mDisplayScale * extGameWidth)) / 2);
          mDisplayDY    = 0;
        }
        else {
          mDisplayScale = (1.0 * newWidth) / gameWidth;
          mDisplayDX    = (int)(mDisplayScale * (gameWidth - extGameWidth) / 2);
          mDisplayDY    = (int)((newHeight - (mDisplayScale * gameHeight)) / 2);
        }
        if (numPlayers > 1) {
          /*
           * In portrait mode during a multiplayer game, display just
           * one game field.  Depending on which player is the local
           * player, display the game field for just that player. This
           * is useful for devices with small screens.
           */
          int orientation = getScreenOrientation();
          if ((orientation == ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT) ||
              (orientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)) {
            if (mLocalInput.playerID == VirtualInput.PLAYER2) {
              mDisplayDX = (int)(-mDisplayScale * gameWidth);
            }
            else {
              mDisplayDX = 0;
            }
          }
        }
        if (numPlayers > 1) {
          mPlayer1DX = (int)(mDisplayDX - (mDisplayScale * (gameWidth / 2)));
        }
        else {
          mPlayer1DX = mDisplayDX;
        }
        mPlayer2DX = (int)(mDisplayDX + (mDisplayScale * (gameWidth / 2)));
        resizeBitmaps();
      }
    }

    /**
     * Create a CPU opponent object (if necessary) and start the thread.
     */
    private void startOpponent() {
      if (mOpponent != null) {
        mOpponent.stopThread();
        mOpponent = null;
      }
      if (mDemo) {
        // The demo: the Expert CPU plays the one game.
        mDemoOverAt = 0;
        mOpponent = new ComputerAI(mFrozenGame1, mPlayer1,
            org.gsanson.frozenbubble.Freile.SKILL_EXPERT);
        mOpponent.start();
        return;
      }
      if ((numPlayers > 1) && mRemoteInput.isCPU) {
        int skill = ComputerAI.getSkill(mContext);
        if (mRemoteInput.playerID == VirtualInput.PLAYER2)
          mOpponent = new ComputerAI(mFrozenGame2, mRemoteInput, skill);
        else
          mOpponent = new ComputerAI(mFrozenGame1, mRemoteInput, skill);
        mOpponent.start();
      }
    }

    public boolean surfaceOK() {
      synchronized(mSurfaceHolder) {
        return mSurfaceOK;
      }
    }

    /**
     * Process function key presses.  Function keys toggle features on
     * and off (e.g., game paused on/off, sound on/off, etc.).
     * @param keyCode - the key code to process.
     * @param updateNow - if true, apply state changes.
     * @param transmit - if true and this is a network game, send the
     * key code over the network.
     */
    public void toggleKeyPress(int keyCode,
                               boolean updateNow,
                               boolean transmit) {
      if (keyCode == KeyEvent.KEYCODE_M)
        muteKeyToggle = !muteKeyToggle;
      else if (keyCode == KeyEvent.KEYCODE_P) {
        if (transmit && (mNetworkManager != null)) {
          mNetworkManager.sendLocalPlayerAction(mLocalInput.playerID,
              false, false, false, keyCode, -1, -1, -1, -1, null,
              mLocalInput.mGameRef.launchBubblePosition);
        }
        pauseKeyToggle = !pauseKeyToggle;
        mGameThread.pauseButtonPressed(pauseKeyToggle);
        if (updateNow) {
          updateStateOnEvent(null);
          /*
           * If the game is running and the pause button was pressed,
           * pause the game.
           */
          if (pauseKeyToggle && (mMode == stateEnum.RUNNING)) {
            pause();
          }
        }
      }
    }

    /**
     * Obtain the current state of a feature toggle key.
     * @param keyCode
     * @return The state of the desired feature toggle key flag.
     */
    public boolean toggleKeyState(int keyCode) {
      if (keyCode == KeyEvent.KEYCODE_M) {
        return muteKeyToggle;
      }
      else if (keyCode == KeyEvent.KEYCODE_P) {
        return pauseKeyToggle;
      }

      return false;
    }

    /**
     * updateStateOnEvent() - a common method to process motion events
     * to set the game state.  When the motion event has been fully
     * processed, this function will return true, otherwise if the
     * calling method should also process the motion event, this
     * function will return false.
     * @param event - the MotionEvent to process for the purpose of
     * updating the game state.  If this parameter is null, then the
     * game state is forced to update if applicable based on the current
     * game state.
     * @return This function returns <code>true</code> to inform the
     * calling function that the game state has been updated and that no
     * further processing is necessary, and <code>false</code> to
     * indicate that the caller should continue processing the motion
     * event.
     */
    private boolean updateStateOnEvent(MotionEvent event) {
      boolean event_action_down = false;

      if (event == null)
        event_action_down = true;
      else if (event.getAction() == MotionEvent.ACTION_DOWN)
        event_action_down = true;

      if (event_action_down) {
        switch (mMode) {
          case PAUSED:
            levelStarted = true;
            if (mNetworkManager != null) {
              if (mShowNetwork) {
                if (mNetworkManager.gameIsReadyForAction()) {
                  mShowNetwork = false;
                  setState(stateEnum.RUNNING);
                  if (mGameListener != null) {
                    mGameListener.onGameEvent(eventEnum.GAME_START);
                  }
                }
                return true;
              }
            }
            else if (mShowScores) {
              mShowScores = false;
              if (numPlayers > 1) {
                setState(stateEnum.RUNNING);
              }
              else {
                if (game1Status == gameEnum.WON) {
                  nextLevel();
                }
                if (getCurrentLevelIndex() != 0) {
                  setState(stateEnum.RUNNING);
                }
              }
              if (mGameListener != null) {
                mGameListener.onGameEvent(eventEnum.GAME_START);
              }
              return true;
            }
            /*
             * The tap that dismisses the pause panel only resumes the
             * game; it must not also aim or fire, since the player
             * couldn't see the board behind the panel.  A new game or
             * level has no panel, so its first tap plays at once.
             */
            boolean covered = mMenuDim || mParBannerHeld ||
                ((mFrozenGame1 != null) && mFrozenGame1.pausePanelShown()) ||
                ((numPlayers > 1) && (mFrozenGame2 != null) &&
                 mFrozenGame2.pausePanelShown());
            setState(stateEnum.RUNNING);
            return covered;

          case RUNNING:
            levelStarted = false;
          default:
            break;
        }
      }
      return false;
    }

    private void updateGameState() {
      if ((mFrozenGame1 == null) ||
          ((numPlayers > 1) &&
           ((mFrozenGame2 == null) ||
            ((mOpponent == null) && mRemoteInput.isCPU)))) {
        return;
      }

      boolean startedNextLevel = false;   // a Puzzle level was won
      boolean packComplete     = false;   // ... and it was the pack's last
      boolean levelComplete    = false;   // ... show its stars and stats
      boolean actionLeft;
      boolean actionRight;
      boolean actionUp;
      boolean actionDown;
      boolean actionTouchFire;
      boolean actionToucheFireATS;
      double  trackBallDx;
      double  touchX;
      double  touchY;
      double  touchDxATS;

      synchronized(input1Lock) {
        actionLeft          = mPlayer1.actionLeft();
        actionRight         = mPlayer1.actionRight();
        actionUp            = mPlayer1.actionUp();
        actionDown          = mPlayer1.actionDown();
        actionTouchFire     = mPlayer1.actionTouchFire();
        actionToucheFireATS = mPlayer1.actionTouchFireATS();
        trackBallDx         = mPlayer1.getTrackBallDx();
        touchX              = mPlayer1.getTouchX();
        touchY              = mPlayer1.getTouchY();
        touchDxATS          = mPlayer1.getTouchDxATS();
      }

      gameEnum game1State = mFrozenGame1.play(actionLeft,
                                              actionRight,
                                              actionUp,
                                              actionDown,
                                              trackBallDx,
                                              actionTouchFire,
                                              touchX,
                                              touchY,
                                              actionToucheFireATS,
                                              touchDxATS);

      if (mDemo) {
        // Ready for the CPU's next move.  A finished game stays on
        // screen for a moment, then the next one starts.
        if (mOpponent != null) {
          mOpponent.clearAction();
        }
        if (mFrozenGame1.getGameResult() == gameEnum.PLAYING) {
          mDemoOverAt = 0;
        }
        else if (mDemoOverAt == 0) {
          mDemoOverAt = System.currentTimeMillis();
        }
        else if ((System.currentTimeMillis() - mDemoOverAt) >=
                 com.efortin.frozenbubble.DemoMode.GAME_OVER_MS) {
          nextLevel();
        }
        return;
      }

      if (numPlayers > 1) {
        synchronized(input2Lock) {
          actionLeft          = mPlayer2.actionLeft();
          actionRight         = mPlayer2.actionRight();
          actionUp            = mPlayer2.actionUp();
          actionDown          = mPlayer2.actionDown();
          actionTouchFire     = mPlayer2.actionTouchFire();
          actionToucheFireATS = mPlayer2.actionTouchFireATS();
          trackBallDx         = mPlayer2.getTrackBallDx();
          touchX              = mPlayer2.getTouchX();
          touchY              = mPlayer2.getTouchY();
          touchDxATS          = mPlayer2.getTouchDxATS();
        }

        gameEnum game2State = mFrozenGame2.play(actionLeft,
                                                actionRight,
                                                actionUp,
                                                actionDown,
                                                trackBallDx,
                                                actionTouchFire,
                                                touchX,
                                                touchY,
                                                actionToucheFireATS,
                                                touchDxATS);

        /*
         * If playing a network game, update the bubble grid checksums.
         */
        if (mNetworkManager != null) {
          mNetworkManager.setLocalChecksum(mLocalInput.mGameRef.gridChecksum);
          mNetworkManager.setRemoteChecksum(mRemoteInput.mGameRef.gridChecksum);
        }

        /*
         * If playing a CPU opponent, notify the computer that the current
         * action has been processed and we are ready for a new action.
         */
        if (mOpponent != null) {
          mOpponent.clearAction();
        }

        /*
         * Obtain the number of attack bubbles to add to each player's
         * attack bar that are being sent by their respective opponents.
         */
        malusBar1.addBubbles(mFrozenGame1.getSendToOpponent());
        malusBar2.addBubbles(mFrozenGame2.getSendToOpponent());

        /*
         * Use the immediate game play result to determine when a player
         * wins or loses during a multiplayer game, as the other player
         * will automatically lose or win, respectively.
         */
        gameEnum game1Result = mFrozenGame1.getGameResult();
        gameEnum game2Result = mFrozenGame2.getGameResult();

        if (game1Result != gameEnum.PLAYING) {
          if (mNetworkManager != null) {
            mNetworkManager.setGameIsFinished();
          }
          if ((game1Result == gameEnum.WON) ||
              (game1Result == gameEnum.NEXT_WON)) {
            mFrozenGame2.setGameResult(gameEnum.LOST);
          }
          else {
            mFrozenGame2.setGameResult(gameEnum.WON);
          }
        }
        else if (game2Result != gameEnum.PLAYING) {
          if (mNetworkManager != null) {
            mNetworkManager.setGameIsFinished();
          }
          if ((game2Result == gameEnum.WON) ||
              (game2Result == gameEnum.NEXT_WON)) {
            if (mHighScoreManager != null) {
              mHighScoreManager.lostLevel();
            }
            mFrozenGame1.setGameResult(gameEnum.LOST);
          }
          else {
            if (mHighScoreManager != null) {
              mHighScoreManager.endLevel(mFrozenGame1.nbBubbles);
            }
            mFrozenGame1.setGameResult(gameEnum.WON);
          }
        }

        /*
         * When playing a network game, only start a new game when the
         * current game is finished, which is indicated when both
         * players have either won or lost.
         *
         * If the opponent in a multiplayer game is the CPU, only start
         * a new game when player 1 provides input, because otherwise
         * the CPU is prone to sneaking a launch attempt in after the
         * game has already been decided.
         *
         * Otherwise, the first player to provide input initiates the
         * new game.
         */
        boolean gameFinished = false;
        if (mNetworkManager != null) {
          gameFinished = mNetworkManager.getGameIsFinished();
        }

        if (((mNetworkManager == null) || gameFinished) &&
            (((game1State == gameEnum.NEXT_LOST) ||
              (game1State == gameEnum.NEXT_WON)) ||
             (!mRemoteInput.isCPU &&
              ((game2State == gameEnum.NEXT_LOST) ||
               (game2State == gameEnum.NEXT_WON))))) {
          boolean player1Won = (game1State == gameEnum.NEXT_WON) ||
                               (game2State == gameEnum.NEXT_LOST);
          if (player1Won) {
            numPlayer1GamesWon++;
          }
          else {
            numPlayer2GamesWon++;
          }
          countRound(player1Won);

          if (mNetworkManager == null) {
            mShowScores = true;
          }

          pause();
          nextLevel();
        }
      }
      else if ((game1State == gameEnum.NEXT_LOST) ||
               (game1State == gameEnum.NEXT_WON )) {
        if (FrozenBubble.arcadeGame) {
          // The game is over: the activity shows a summary (see
          // FrozenBubble.showArcadeSummary()) instead of the score table.
          game1Status = gameEnum.WON;
          pauseForGameOver();
          Stats.add(Stats.ARCADE_GAMES, 1);
          Stats.save();
        }
        else if (game1State == gameEnum.NEXT_WON) {
          Stats.add(Stats.PUZZLE_WON, 1);
          Stats.save();
          /*
           * Puzzle: straight on to the next level, with no high score
           * screen in between (the best scores show in Choose Level).
           * After the last level, wait (as before) for the credits or
           * the "pack complete" message.
           */
          game1Status = gameEnum.WON;
          String daily = FrozenBubble.dailyDate;
          // One level, then a popup: the Daily Puzzle and an editor test.
          boolean oneLevel = (daily != null) || FrozenBubble.editorTest;
          if (FrozenBubble.editorTest) {
            FrozenBubble.editorTestShots = mFrozenGame1.nbBubbles;
          }
          else if (daily != null) {
            // The Daily Puzzle: its best score and the streak.  Its one
            // level then ends like a pack (the activity shows the
            // Daily Puzzle's popup).
            com.efortin.frozenbubble.DailyPuzzle.recordWin(
                mContext, daily, mFrozenGame1.nbBubbles);
          }
          else {
            lastLevelResult = levelResult();
          }
          nextLevel();
          if (!oneLevel) {
            // Wait on the next level while the activity shows the
            // level's stars and stats (Next Level, Play Again, Quit).
            // After the pack's last level, Next Level shows "Pack
            // Complete!".
            pauseForGameOver();
            lastLevelWasPackEnd = (getCurrentLevelIndex() == 0);
            levelComplete = true;
          }
          else if (getCurrentLevelIndex() == 0) {
            // The last level of the pack: wait while the activity shows
            // "Pack Complete!" (Next Pack, Play Again, Choose Level, Quit).
            pauseForGameOver();
            packComplete = true;
          }
          else {
            startedNextLevel = true;
          }
        }
        else {
          Stats.add(Stats.PUZZLE_LOST, 1);
          Stats.save();
          game1Status = gameEnum.LOST;
          newGame(false);
        }
      }

      if (mGameListener != null) {
        if (game1State == gameEnum.NEXT_WON) {
          mGameListener.onGameEvent(eventEnum.GAME_WON);
        }
        else if (game1State == gameEnum.NEXT_LOST){
          mGameListener.onGameEvent(eventEnum.GAME_LOST);
        }
        if (startedNextLevel) {
          mGameListener.onGameEvent(eventEnum.GAME_START);
        }
        if (packComplete) {
          mGameListener.onGameEvent(eventEnum.PACK_COMPLETE);
        }
        if (levelComplete) {
          mGameListener.onGameEvent(eventEnum.LEVEL_COMPLETE);
        }
      }
    }

    /**
     * Use the player 1 horizontal screen offset to adjust the
     * playfield horizontal touch position.
     * @param x - the raw horizontal touch coordinate.
     * @return The adjusted horizontal touch position.
     */
    private double xFromScr(float x) {
      return (x - mPlayer1DX) / mDisplayScale;
    }

    private double yFromScr(float y) {
      return (y - mDisplayDY) / mDisplayScale;
    }
  }

  /**
   * <code>GameView</code> class constructor.
   * @param context - the application context.
   * @param attrs - the compiled XML attributes for the superclass.
   */
  public GameView(Context context, AttributeSet attrs) {
    super(context, attrs);
    //Log.i("frozen-bubble", "GameView constructor");
    init(context, 1, (int) VirtualInput.PLAYER1, FrozenBubble.HUMAN,
         FrozenBubble.LOCALE_LOCAL, FrozenBubble.arcadeGame, null, 0);
  }

  /**
   * <code>GameView</code> class constructor.
   * @param context - the application context.
   * @param levels - the single player game levels (can be null).
   * @param startingLevel - the single player game starting level.
   */
  public GameView(Context context, byte[] levels, int startingLevel) {
    super(context);
    //Log.i("frozen-bubble", "GameView constructor");
    init(context, 1, (int) VirtualInput.PLAYER1, FrozenBubble.HUMAN,
         FrozenBubble.LOCALE_LOCAL, FrozenBubble.arcadeGame, levels,
         startingLevel);
  }

  /**
   * <code>GameView</code> class constructor.
   * @param context - the application context.
   * @param numPlayers - the number of players (1 or 2).
   * @param myPlayerId - the local player ID (1 or 2).
   * @param opponentId - the opponent type ID, human or CPU.
   * @param gameLocale - the game topology, which can be either local,
   * or distributed over various network types.
   * @param arcadeGame - arcade game mode flag.
   */
  /** Demo mode: the CPU plays Arcade behind the menu (see DemoMode). */
  private boolean mDemo = false;
  /** When the demo's game ended (0 while it plays). */
  private long    mDemoOverAt = 0;

  /**
   * The demo game: Arcade, played by the Expert CPU, with no sound,
   * scores or saving.  It never takes focus, so the menu keeps it.
   * Start it with startDemo(); stop it with cleanUp().
   */
  public GameView(Context context, boolean demo) {
    super(context);
    mDemo = demo;
    init(context, 1, (int) VirtualInput.PLAYER1, FrozenBubble.HUMAN,
         FrozenBubble.LOCALE_LOCAL, true, null, 0);
    setFocusable(false);
    setFocusableInTouchMode(false);
  }

  /** Start the demo game playing. */
  public void startDemo() {
    mGameThread.setState(stateEnum.RUNNING);
  }

  public GameView(Context context,
                  int numPlayers,
                  int myPlayerId,
                  int opponentId,
                  int gameLocale,
                  boolean arcadeGame) {
    super(context);
    //Log.i("frozen-bubble", "GameView constructor");
    init(context, numPlayers, myPlayerId, opponentId, gameLocale, arcadeGame, null, 0);
  }

  private boolean checkImmediateAction() {
    boolean actNow = false;
    /*
     * Preview the current action if one is available to see if it
     * contains an asynchronous action (e.g., launch bubble swap).
     */
    PlayerAction previewAction = mNetworkManager.getRemoteActionPreview();

    if (previewAction != null) {
      actNow = previewAction.compress || previewAction.swapBubble;
    }

    return actNow;
  }

  public void cleanUp() {
    //Log.i("frozen-bubble", "GameView.cleanUp()");
    cleanUpNetworkManager();

    mPlayer1.init();
    mPlayer2.init();

    if (mOpponent != null)
      mOpponent.stopThread();
    mOpponent = null;

    /*
     * Stop the game thread first.  It used to be stopped only when the
     * player chose Exit, so when Android closed the game screen any other
     * way (dark mode or language change, split screen, low memory), the
     * old thread kept looping in the background for good.
     */
    mGameThread.stopAndWait();
    mGameThread.cleanUp();
  }

  private void cleanUpNetworkManager() {
    if (mNetworkManager != null)
      mNetworkManager.cleanUp();
    mNetworkManager = null;
  }

  /**
   * <code>GameView</code> object initialization.
   * @param context - the application context.
   * @param numPlayers - the number of players (1 or 2).
   * @param myPlayerId - the local player ID (1 or 2).
   * @param opponentId - the opponent type ID, human or CPU.
   * @param gameLocale - the game topology, which can be either local,
   * or distributed over various network types.
   * @param arcadeGame - arcade game mode flag.
   * @param levels - the single player game levels (can be null).
   * @param startingLevel - the single player game starting level.
   */
  private void init(Context context,
                    int numPlayers,
                    int myPlayerId,
                    int opponentId,
                    int gameLocale,
                    boolean arcadeGame,
                    byte[] levels,
                    int startingLevel) {
    mContext = context;
    Effects.init(context);
    this.gameLocale = gameLocale;
    this.numPlayers = numPlayers;
    SurfaceHolder holder = getHolder();
    holder.addCallback(this);
    mOpponent = null;

    numPlayer1GamesWon = 0;
    numPlayer2GamesWon = 0;

    boolean isRemote = gameLocale != FrozenBubble.LOCALE_LOCAL;
    boolean isCPU    = (opponentId == FrozenBubble.CPU) && !isRemote;

    if (myPlayerId == VirtualInput.PLAYER1) {
      mPlayer1 = new PlayerInput(VirtualInput.PLAYER1, false, false);
      mPlayer2 = new PlayerInput(VirtualInput.PLAYER2, isCPU, isRemote);
      mLocalInput  = mPlayer1;
      mRemoteInput = mPlayer2;
    }
    else {
      mPlayer1 = new PlayerInput(VirtualInput.PLAYER1, isCPU, isRemote);
      mPlayer2 = new PlayerInput(VirtualInput.PLAYER2, false, false);
      mLocalInput  = mPlayer2;
      mRemoteInput = mPlayer1;
    }

    /*
     * Create the player input mutexes.
     */
    input1Lock = new Object();
    input2Lock = new Object();

    /*
     * Create a network game manager if this is a network game.
     */
    mNetworkManager = null;
    if ((gameLocale == FrozenBubble.LOCALE_BLUETOOTH) ||
        (gameLocale == FrozenBubble.LOCALE_WIFI     )) {
      connectEnum mode;
      if (gameLocale == FrozenBubble.LOCALE_BLUETOOTH) {
        mode = connectEnum.BLUETOOTH;
      }
      else {
        mode = connectEnum.UDP_MULTICAST;
      }
      mNetworkManager = new NetworkManager(context,
                                           mode,
                                           mLocalInput,
                                           mRemoteInput);
      remoteInterface = mNetworkManager.getRemoteInterface();
    }

    /*
     * Give this view focus-ability for improved compatibility with
     * various input devices.
     */
    setFocusable(true);
    setFocusableInTouchMode(true);

    /*
     * Create and start the game thread.
     */
    if (numPlayers > 1) {
      mGameThread = new GameThread(holder);
    }
    else {
      mGameThread = new GameThread(holder, levels, startingLevel, arcadeGame);
    }
    mGameThread.setRunning(true);
    mGameThread.start();
  }

  public GameThread getThread() {
    return mGameThread;
  }

  /**
   * @return the Y position within this view of a game Y coordinate, for
   * placing UI (such as the pause menu) relative to the playfield.
   */
  public int gameToViewY(double gameY) {
    return mGameThread.gameToViewY(gameY);
  }

  private void monitorRemotePlayer() {
    if ((mNetworkManager != null) && (mRemoteInput != null)) {
      /*
       * Check the remote player interface for game field updates.
       * Reject the game field data if it doesn't correspond to the
       * latest remote player game field.  This is determined based on
       * whether the game field data action ID matches the latest remote
       * player action ID.
       */
      if (remoteInterface.gotFieldData) {
        if (mNetworkManager.getLatestRemoteActionId() ==
            remoteInterface.gameFieldData.localActionID) {
          setPlayerGameField(remoteInterface.gameFieldData);
        }
        remoteInterface.gotFieldData = false;
      }

      /*
       * Once the game is ready, if the game thread is not running, then
       * allow the remote player to update the game thread state.
       *
       * If an asynchronous action is available or we are clear to
       * perform a synchronous action, retrieve and clear the current
       * available action from the action queue.
       */
      if (mNetworkManager.gameIsReadyForAction() && (checkImmediateAction() ||
          mRemoteInput.mGameRef.getOkToFire() ||
          (mGameThread.mMode != stateEnum.RUNNING))) {
        if (mNetworkManager.getRemoteAction()) {
          setPlayerAction(remoteInterface.playerAction);
          remoteInterface.gotAction = false;
        }
        else if (mRemoteInput.mGameRef.getOkToFire()) {
          mNetworkManager.checkRemoteChecksum();
        }
      }
    }
  }

  @Override
  public boolean onGenericMotionEvent(MotionEvent event) {
    boolean handled = false;
    float   x       = event.getAxisValue(MotionEvent.AXIS_HAT_X);
    float   y       = event.getAxisValue(MotionEvent.AXIS_HAT_Y);
    int     keyCode = KeyEvent.KEYCODE_UNKNOWN;

    if (event.getAction() == MotionEvent.ACTION_MOVE) {
      if (y != 0.0f) {
        if (y < 0.0f) {
          keyCode = KeyEvent.KEYCODE_DPAD_UP;
        }
        else {
          keyCode = KeyEvent.KEYCODE_DPAD_DOWN;
        }
      }
  
      if (x != 0.0f) {
        if (x > 0.0f) {
          keyCode = KeyEvent.KEYCODE_DPAD_RIGHT;
        }
        else {
          keyCode = KeyEvent.KEYCODE_DPAD_LEFT;
        }
      }
  
      if (keyCode != KeyEvent.KEYCODE_UNKNOWN) {
        handled = mGameThread.doKeyDown(keyCode, event.getDeviceId());
      }
      else {
        handled = mGameThread.doKeyUp(event.getDeviceId());
      }
    }

    return handled || super.onGenericMotionEvent(event);
  }

  @Override
  public boolean onKeyDown(int keyCode, KeyEvent event) {
    //Log.i("frozen-bubble", "GameView.onKeyDown()");
    return mGameThread.doKeyDown(keyCode, event.getDeviceId()) ||
           super.onKeyDown(keyCode, event);
  }

  @Override
  public boolean onKeyUp(int keyCode, KeyEvent event) {
    //Log.i("frozen-bubble", "GameView.onKeyUp()");
    return mGameThread.doKeyUp(event.getDeviceId()) ||
           super.onKeyUp(keyCode, event);
  }

  @Override
  public boolean onTouchEvent(MotionEvent event) {
    //Log.i("frozen-bubble", "GameView.onTouchEvent()");
    return mGameThread.doTouchEvent(event) ||
           super.onTouchEvent(event);
  }

  @Override
  public boolean onTrackballEvent(MotionEvent event) {
    //Log.i("frozen-bubble", "event.getX(): " + event.getX());
    //Log.i("frozen-bubble", "event.getY(): " + event.getY());
    return mGameThread.doTrackballEvent(event) ||
           super.onTrackballEvent(event);
  }

  @Override
  public void onWindowFocusChanged(boolean hasWindowFocus) {
    //Log.i("frozen-bubble", "GameView.onWindowFocusChanged()");
    super.onWindowFocusChanged(hasWindowFocus);
    if (!hasWindowFocus) {
      if (mNetworkManager != null) {
        mNetworkManager.pause();
      }
      if (mGameThread != null)
        mGameThread.pause();
    }
    else if (mNetworkManager != null) {
      mNetworkManager.unPause();
    }
  }

  /**
   * Set the player action for a remote player - as in a person playing
   * via a client device over a network.
   * @param newAction - the object containing the remote input info.
   */
  private void setPlayerAction(PlayerAction newAction) {
    if ((newAction != null) && (mGameThread != null)) {
      mGameThread.setPlayerAction(newAction);
    }
  }

  /**
   * Set the remote player client game field.
   * @param newGameField - the object containing the remote field data.
   */
  private void setPlayerGameField(GameFieldData newField) {
    if (newField == null) {
      return;
    }

    FrozenGame gameRef;

    if (newField.playerID == VirtualInput.PLAYER1) {
      gameRef = mPlayer1.mGameRef;
    }
    else if (newField.playerID == VirtualInput.PLAYER2) {
      gameRef = mPlayer2.mGameRef;
    }
    else {
      return;
    }

    /*
     * Set the bubble grid, and lower the compressor and bubbles in play
     * to the required number of compressor steps.
     */
    gameRef.setGrid(newField.gameField, newField.compressorSteps);

    /*
     * Set the launcher bubble colors.
     */
    gameRef.setLaunchBubbleColors(newField.launchBubbleColor,
                                  newField.nextBubbleColor,
                                  gameRef.getNewNextColor());

    /*
     * Set the current value of the attack bar.
     */
    gameRef.malusBar.setAttackBubbles(newField.attackBarBubbles, null);
  }

  public void surfaceChanged(SurfaceHolder holder, int format, int width,
                             int height) {
    //Log.i("frozen-bubble", "GameView.surfaceChanged");
    mGameThread.setSurfaceSize(width, height);
    requestFrameRate(holder);
  }

  /**
   * On the GPU path, ask for the screen's highest refresh rate (up to
   * 120 Hz) for smooth motion; otherwise state no preference.  Android
   * 11+ only; the system may still choose a lower rate.
   */
  private void requestFrameRate(SurfaceHolder holder) {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) {
      return;
    }
    float best = 0f;
    android.view.Display display = getDisplay();
    if (mGameThread.isSmooth() && (display != null)) {
      android.view.Display.Mode current = display.getMode();
      for (android.view.Display.Mode mode : display.getSupportedModes()) {
        if ((mode.getPhysicalWidth()  == current.getPhysicalWidth()) &&
            (mode.getPhysicalHeight() == current.getPhysicalHeight())) {
          best = Math.max(best, mode.getRefreshRate());
        }
      }
      best = Math.min(best, 120f);
    }
    try {
      holder.getSurface().setFrameRate(best,
          android.view.Surface.FRAME_RATE_COMPATIBILITY_DEFAULT);
    } catch (RuntimeException e) {
      // Not supported here; the default rate is fine.
    }
  }

  /** Options key: use the original low-resolution art instead of HD. */
  public static final String KEY_ORIGINAL_ART = "original_art_option";

  /**
   * @return the HD resource, or the original when "Use Original Art" is
   * switched on (for screens outside the game view).
   */
  public static int chooseArt(Context context, int hdId, int originalId) {
    return Prefs.get(context)
        .getBoolean(KEY_ORIGINAL_ART, false) ? originalId : hdId;
  }

  /** Options key: draw the game with the GPU (Android 8+). */
  public static final String KEY_GPU_RENDERING = "gpu_rendering_option";

  public void surfaceCreated(SurfaceHolder holder) {
    //Log.i("frozen-bubble", "GameView.surfaceCreated()");
    mGameThread.setRenderMode(Prefs.get(mContext)
        .getBoolean(KEY_GPU_RENDERING, true));
    mGameThread.setSurfaceOK(true);
  }

  public void surfaceDestroyed(SurfaceHolder holder) {
    //Log.i("frozen-bubble", "GameView.surfaceDestroyed()");
    mGameThread.setSurfaceOK(false);
  }
}
