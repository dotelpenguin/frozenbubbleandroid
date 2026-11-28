/*
 *                 [[ Frozen-Bubble ]]
 *
 * Copyright (c) 2000-2003 Guillaume Cottenceau.
 * Java sourcecode - Copyright (c) 2003 Glenn Sanson.
 * MOD player source - Copyright (c) 2011 Patrick Casey.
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

//
// This class is for a separate thread to control the modplug player,
// getting commands from the Activity.
//
// TODO:  Needs more error checking - I ignore the minbuffer size when
//        getting the audio track, LoadMODData() may fail, etc.
//
// Typical call order:
//
// PlayerThreadOLD() - to get player instance (in top most activity
//                     that will use music)
// LoadMODData()     - to call libmodplug's Load() function with the
//                     MOD data
// or
// PlayerThreadOLD(moddatabuffer) - to get player instance and load
//                                  data in one call
// then
// start()
//
// Then when changing songs (i.e. new game level or transition to
// another sub-activity, etc.) 
//
// PausePlay()
// UnLoadMod()
// LoadMODData(newmodfiledata)
// UnPausePlay()
// repeat...
//
// *NOTE*
// This class assumes there's only one player thread for a whole
// application (all activities) thus the static lock objects (mPVlock,
// mRDlock) below, and lots of other probably bad coding practice
// below... :-(  
//
// For a multi-Activity application, you can try the TakeOwnership()
// and GiveUpOwnership() calls, e.g. TakeOwnership(this) in an
// Activity's OnCreate(), and then GiveUpOwnership(this) in onPause().
//
//

package com.peculiargames.andmodplug;

import android.media.AudioFormat;
import android.media.AudioTrack;
import android.util.Log;

/**
 * Player class for MOD/XM song files (extends Java Thread). Has
 * methods to load song file data, play the song, get information about
 * the song, pause, unpause, etc.
 * <p><b>Typical call order:</b>
 * <br><code>// get player instance (in topmost activity, etc.)
 * <br>pt = PlayerThread();
 * <br>pt.loadModuleData();  // load MOD/XM data into player</code>
 * <br><b>or:</b><br>
 * <code>// get player & load data in one call
 * <br>pt = PlayerThread(modDataBuffer);</code>
 * <br><b>then:</b><br>
 * <code>pt.start();  // start thread (playing song)</code><br>
 * <b>To play a different song:</b> 
 * <br><code>// changing songs...
 * <br>pt.pausePlay();
 * <br>pt.unLoadMod();
 * <br>pt.loadModuleData(newModFileData);
 * <br>pt.unPausePlay();
 * <br>// repeat...</code>
 * @version 1.0
 * @author P.A. Casey (crow) Peculiar-Games.com
 * @author Eric Fortin
 *
 */
public class PlayerThread extends Thread {

  public  final static String VERS      = "1.0";
  private final static String LOGPREFIX = "PLAYERTHREAD";

  /*
   * Constant for <code>setPatternLoopRange()</code> calls - change to
   * new pattern range immediately.
   */
  public final static int PATTERN_CHANGE_IMMEDIATE = 1;

  /*
   * Constant for <code>setPatternLoopRange()</code> calls - change to
   * new pattern range after currently playing pattern finishes.
   */
  public final static int PATTERN_CHANGE_AFTER_CURRENT = 2;

  /*
   * Constant for <code>setPatternLoopRange()</code> calls - change to
   * new pattern range after current range of patterns finishes playing.
   */
  public final static int PATTERN_CHANGE_AFTER_GROUP = 3;

  /*
   * Constant for <code>setLoopCount()</code> calls - loop song forever.
   */
  public final static int LOOP_SONG_FOREVER = -1;

  /*
   * Limit volume volume steps to 8 steps (just an arbitrary decision).
   * There's also a setVolume() method that accepts a float.
   */
  public final static float[] sVolume_floats = {0.0f, 0.125f, 0.25f, 0.375f,
                                                0.5f, 0.625f, 0.75f, 1.0f};

  /*
   * Lock for every call into libmodplug.  The native library holds one
   * song for the whole app, shared by every player (the menu music, the
   * game music, the credits music), so the lock must be shared too: a
   * per-player lock let one player unload or replace the song while
   * another player's thread was reading sound data from it, which could
   * crash in native code.
   */
  private static final Object sRDlock = new Object();

  /** Lock for the bass hits below. */
  private static final Object sBassLock = new Object();
  /** The phone's own output delay, after the audio track (a guess). */
  private static final long   OUTPUT_LATENCY_NANOS = 30000000L;
  /** Frames written to the audio track since it last started. */
  private long        mFramesWritten = 0;

  /*
   * Bass hits, for the bubbles' beat pulse: moments when the song's low
   * end (below about 90 Hz, steeply: bass drum, deep bass notes) jumps
   * up, found in each packet of sound before it is played.  Kept as the times they
   * will be heard, with a strength from 0.4 to 1.  Works for every kind
   * of song, AdLib too.
   */
  private static final int     BASS_HITS      = 16;
  private static final long[]  sBassAt        = new long[BASS_HITS];
  private static final float[] sBassLevel     = new float[BASS_HITS];
  private static int           sBassNext      = 0;
  private static int           sBassCount     = 0;
  private static final double  BASS_CUTOFF_HZ = 90.;
  /** A hit: bass energy this many times its recent average. */
  private static volatile double BASS_RISE      = 2.2;
  /** At most one hit in this time (so a busy bass line isn't busy). */
  private static volatile long   BASS_GAP_NANOS = 140000000L;
  /**
   * Bluetooth headphones and speakers play sound later than the phone's
   * own speaker (their own buffering, not counted by the audio track):
   * a typical extra delay.
   */
  private static final long   BLUETOOTH_LATENCY_NANOS = 180000000L;

  /**
   * How many bass hits count (Effects, Beat Pulse menu, "Pulses").
   * @param rise - a hit is bass energy this many times its recent
   * average (higher: fewer hits).
   * @param gapMs - at least this long between hits.
   */
  public static void setBassSensitivity(double rise, int gapMs) {
    BASS_RISE      = rise;
    BASS_GAP_NANOS = gapMs * 1000000L;
  }

  /** Whether the music is playing through Bluetooth (or a hearing aid). */
  private boolean playingOnBluetooth() {
    try {
      android.media.AudioDeviceInfo d = mMyTrack.getRoutedDevice();
      if (d == null) {
        return false;
      }
      int t = d.getType();
      return (t == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) ||
             (t == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO) ||
             (t == android.media.AudioDeviceInfo.TYPE_HEARING_AID) ||
             (t == 26) || (t == 27) || (t == 30);  // BLE headset, speaker, broadcast
    } catch (RuntimeException e) {
      return false;
    }
  }
  private double  mBassLp1, mBassLp2, mBassLp3, mBassLp4;  // low-pass
  private double  mBassAvg     = 0;     // slow average of bass energy
  private double  mBassPrev    = 0;     // last window's bass energy
  private long    mBassWindows = 0;     // 5 ms windows since the last hit
  private final int[]   mBassHitFrame = new int[64];
  private final float[] mBassHitLevel = new float[64];
  private int     mBassHitCount;

  /*
   * Private audio playback control flags.
   */
  private boolean mFlushed   = false;
  private boolean mPaused    = false;
  private boolean mPausedWas = false;
  private boolean mRunning   = true;

  /*
   * Android will report the minimum buffer size needed to keep playing
   * audio at our requested rate smoothly.
   */
  private int mMinbuffer;
  private int mModsize;  // holds the size in bytes of the MOD file
  private final static int BUFFERSIZE = 20000;  // the sample buffer size
  private AudioTrack mMyTrack;
  private boolean mLoadOk;
  /*
   * The loaded song is an AdLib song (.ROL), played by the AdLib engine
   * instead of libmodplug.
   */
  private boolean mAdlib;

  /*
   * Variables for storing info about the MOD file currently loaded.
   */
  private String  mModname;
  private int     mNumChannels;
  private int     mRate;
  private int     posWas;
  private boolean songFinished;
  private boolean songFinishedWas;

  /*
   * Track if player has started (after loading a new MOD).
   */
  private boolean playerStarted;

  /*
   * Start the player in a paused state?
   */
  private boolean startPaused;

  /*
   * Audio sampling rate definitions.
   */
  private static final int NUM_RATES = 5;
  private final int[] try_rates = {44100, 32000, 22000, 16000, 8000};

  /*
   * Static initializer block.  This block is executed if a static
   * PlayerThread field is accessed, even without prior instantiation
   * of a PlayerThread object. 
   */
  static {
    try {
      System.loadLibrary("modplug-"+VERS);
      //System.loadLibrary("modplug");
    } catch (UnsatisfiedLinkError ule) {
      Log.e(LOGPREFIX, "WARNING: Could not load libmodplug-"+VERS+".so");
      Log.e(LOGPREFIX, "------ older or differently named libmodplug???");
    }
  }

  //********************************************************************
  // Listener interface for various events
  //********************************************************************

  /*
   * Event types enumeration.
   */
  public static enum eventEnum {
    PLAYER_STARTED,
    PATTERN_CHANGE,
    SONG_COMPLETED;
  }

  /**
   * Music player event listener set.
   * @author P.A. Casey (crow) Peculiar-Games.com
   *
   */
  public interface PlayerListener {
    public abstract void onPlayerEvent(eventEnum event);
  }

  private PlayerListener mPlayerListener = null;

  public void setPlayerListener(PlayerListener pl) {
    mPlayerListener = pl;
  }

  /*
   * Here's (one of) the constructor(s) - grabs an audio track and loads
   * a MOD file.
   *
   * MOD file data has already been read in (using a FileStream) by the
   * caller -- that functionality could probably be included here, but
   * for now we'll do it this way.
   *
   * You could use this in the top parent activity (like a game menu)
   * to create a PlayerThread and load the MOD data in one call.
   */

  /**
   * Allocates a MOD/XM/etc. song PlayerThread  
   * <p>The modData argument is a byte[] array with the MOD file
   * preloaded into it. The desiredRate argument is a specifier that
   * attempts to set the rate audio data will play at - will be
   * overridden if the OS doesn't allow that rate. 
   * @param modData - A byte[] array containing the MOD file data.
   * @param desiredRate - Rate of playback (e.g. 44100Hz, or 0 for
   * default rate) for system audio data playback.
   */
  public PlayerThread(byte[] modData, int desiredRate) {
    /*
     * Just call the regular constructor and then load in the supplied
     * MOD file data.
     */
    this(desiredRate);

    /*
     * Load the module file (data) into libmodplug and initialize module
     * information variables.
     */
    loadModuleInfo(modData);
  }

  /**
   * Allocates a MOD/XM/etc. song PlayerThread.  This method just gets
   * an audio track. The MOD file will be loaded later with a call to
   * LoadMODData().
   * <p>The desiredRate argument is a specifier that attempts to set the
   * rate audio data will play at - will be overridden if the OS doesn't
   * allow that rate.
   * <p>General call order when using this constructor is:
   * <br><code>pt = new PlayerThread(0);
   * <br>pt.loadModuleData(modData);
   * <br>pt.start();</code>
   * @param desiredRate - Rate of playback (e.g. 44100Hz, or 0 for
   * default rate) for system audio data playback.
   */
  public PlayerThread(int desiredRate) {
    /*
     * No Activity owns this player yet.
     */
    mMyTrack      = null;
    startPaused   = false;
    playerStarted = false;

    /*
     * Try to get the audio track.  This also sets the native player's
     * sample rate, so it is done under the shared native lock.
     */
    synchronized(sRDlock) {
      if (!getAndroidAudioTrack(desiredRate)) {
        return;
      }
    }
  }

  /**
   * Determine when a song has played to completion.  This method also
   * detects when a looping track has started over from the beginning.
   */
  private void checkSongCompleted() {
    int posNow = getCurrentPos();

    if ((posNow >= posWas) && (posNow < getMaxPos())) {
      songFinished = false;
    }

    if (!songFinished && ((posNow < posWas) || (posNow >= getMaxPos()))) {
      songFinished = true;
    }

    posWas = posNow;
  }

  private void cleanUp() {
    mModname = null;
    /*
     * Release the audio track resources.
     */
    if (mMyTrack != null)
    {
      mMyTrack.release();
      mMyTrack = null;
    }
  }

  /**
   * Close the native internal tracker library (libmodplug) and
   * deallocate any resources.
   */
  public void closeLibModPlug() {
    synchronized(sRDlock) {
      mLoadOk = false;
      mAdlib  = false;
      ModPlug_JUnload();
      AdLib_JUnload();
      ModPlug_CloseDown();
    }
  }

  /**
   * Try to get an Android stereo audio track used by the various
   * constructors.
   */
  private boolean getAndroidAudioTrack(int desiredRate) {
    int rateIndex = 0;

    /*
     * Get a stereo audio track from Android.
     *
     * PACKETSIZE is the amount of data we request from libmodplug,
     * minbuffer is the size Android tells us is necessary to play
     * smoothly for the rate, configuration we want and is a separate
     * buffer the OS handles.
     *
     * Init the track and player for the desired rate, or if none
     * specified, highest possible.
     */
    if (desiredRate == 0) {
      boolean success = false;
      while (!success && (rateIndex < NUM_RATES)) {
        try {
          mMinbuffer = AudioTrack.getMinBufferSize(try_rates[rateIndex],
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT);
          mMyTrack = newTrack(try_rates[rateIndex], mMinbuffer);
          /*
           * Init the Modplug player for this sample rate.
           */
          ModPlug_Init(try_rates[rateIndex]);
          AdLib_Init(try_rates[rateIndex]);
          success = true;
        } catch (IllegalArgumentException | UnsupportedOperationException e) {
          rateIndex++;
        }
      }
    }
    else {
      mMinbuffer = AudioTrack.getMinBufferSize(desiredRate,
        AudioFormat.CHANNEL_OUT_STEREO,
        AudioFormat.ENCODING_PCM_16BIT);
      mMyTrack = newTrack(desiredRate, mMinbuffer);
      /*
       * Init the Modplug player for this sample rate.
       */
      ModPlug_Init(desiredRate);
      AdLib_Init(desiredRate);
    }

    if (desiredRate == 0) {
      if (rateIndex < NUM_RATES) {
        mRate = try_rates[rateIndex];
      }
      else {
        mMyTrack = null;
        mRate    = 0;
      }
    }
    else {
      mRate = desiredRate;
    }

    if (mMyTrack == null) {
      /*
       * Couldn't get an audio track so return false to caller.
       */
      return false;
    }
    else {
      /*
       * An audio track was successfully created, so check if the
       * appropriate resources were acquired for audio streaming.  If
       * not, then attempt to re-create the audio track one more time.
       */
      switch(mMyTrack.getState()) {
        case AudioTrack.STATE_INITIALIZED:
           break;
        default:
          mMyTrack = newTrack(mRate, mMinbuffer * 2);
          break;
      }
    }
    /*
     * Got the audio track!
     */
    return true;
  }

  /**
   * Loads MOD/XM,etc. song data for playback.  Call
   * <code>pausePlay()</code> if a song is currently playing prior to
   * invoking this method.
   * <p>The modData argument is a byte[] array with the MOD containing
   * the song file data.
   * <p>Example of loading the data:<br><code>
   * modfileInStream = getResources().openRawResource(R.raw.coolxmsong);
   * <br>try {<br>
   * modsize = modfileInStream.read(modData,0,
   * modfileInStream.available());
   * <br>} catch (IOException e) {
   * <br>e.printStackTrace();
   * <br>}</code>
   * @param modData - A byte[] array containing the MOD file data.
   */
  public void loadModuleData(byte[] modData) {
    /*
     * Unload the old song and load the new one in one step, so no other
     * player's thread reads from the native song in between.
     */
    synchronized(sRDlock) {
      unLoadMod();

      /*
       * Load the module file (data) into libmodplug and initialize
       * module information variables.
       */
      loadModuleInfo(modData);
    }

    /*
     * Re-init this flag so that an event will be passed to the
     * PlayerListener after the first write() to the AudioTrack - when
     * I assume music will actually start playing...
     */
    synchronized(this) {
      playerStarted = false;
    }
  }

  /**
   * Loads an AdLib song (.ROL) and its instrument bank (.BNK) for
   * playback, as <code>loadModuleData()</code> does for MOD/XM songs.
   * @return <code>true</code> if the song and bank could be used.
   */
  public boolean loadAdlibData(byte[] rol, byte[] bnk) {
    synchronized(sRDlock) {
      unLoadMod();
      mLoadOk = AdLib_JLoad(rol, bnk);
      mAdlib  = mLoadOk;
      if (mLoadOk) {
        mModname        = AdLib_JGetName();
        mNumChannels    = 9;   // the OPL2 FM chip's voices
        posWas          = 0;
        songFinished    = false;
        songFinishedWas = false;
      }
    }
    synchronized(this) {
      playerStarted = false;
    }
    return mLoadOk;
  }

  /**
   * Load the module file (data) into libmodplug.
   * <p>If the module loads successfully, initialize module info (name
   * and number of tracks, track playback location, etc.).
   */
  private void loadModuleInfo(byte[] modData) {
    synchronized(sRDlock) {
      mAdlib  = false;
      mLoadOk = ModPlug_JLoad(modData, modData.length);

      if (mLoadOk) {
        mModname        = ModPlug_JGetName();
        mNumChannels    = ModPlug_JNumChannels();
        posWas          = 0;
        songFinished    = false;
        songFinishedWas = false;
      }
    }
  }

  /*
   * MOD file info retrieval methods.
   */

  /**
   * Get the name of the song.
   * @return the name of the song (from the MOD/XM file header)
   */
  public String getModName() {
    return mModname;
  }

  /**
   * Get the file size of the MOD/XM song.
   * @return the size of the song file
   */
  public int getModSize() {
    return mModsize;
  }

  /**
   * Get the number of channels used in the song (MOD/XM songs
   * typically use from 4 to 32 channels in a pattern, mixed together
   * for awesomeness).
   * @return the number of channels the song uses
   */
  public int getNumChannels() {
    return mNumChannels;
  }

  public int getRate() {
    return mRate;
  }

  /**
   * Pauses playback of the current song.
   * @param immediate - if <code>true</code>, <code>pause()</code> then
   * <code>flush()</code> the audio stream to immediately stop audio
   * playback, otherwise simply <code>stop()</code> the audio stream
   * which continues playing until the last buffer written has been
   * played to completion. 
   * @return <code>true</code> if the song was successfully paused.
   */
  public boolean pausePlay(boolean immediate) {
    boolean paused = false;

    /*
     * Set the control flags to stop playback and suspend the thread.
     */
    mPaused    = true;
    mPausedWas = true;
    clearBassHits();

    if (mMyTrack != null)
    {
      /*
       * This check is usually not needed before stopping the audio
       * track, but we seem to get an uninitialized audio track here
       * occasionally, which throws an IllegalStateException.
       */
      if (mMyTrack.getState() == AudioTrack.STATE_INITIALIZED) try {
        if (immediate) {
          mMyTrack.pause();
          if (mMyTrack != null) {
            mMyTrack.flush();
            mFlushed = true;
          }
        }
        else {
          mMyTrack.stop();
        }
        paused = true;
      } catch (NullPointerException npe) {
        /*
         * mMyTrack may be destroyed in a different process, so the
         * slim possibility exists that we may invoke it when it has
         * been nullified.
         */
      } catch (IllegalStateException ise) {
        /*
         * Nothing to do here, so just try to continue gracefully.
         */
      }
    }

    return paused;
  }

  /**
   * The thread's run() call, where the modules are played.
   * <p>Start playing the MOD/XM song (hopefully it's been previously
   * loaded using <code>loadModuleData()</code> or
   * <code>loadModuleResource()</code> ;)
   */
  public void run() {
    boolean patternChange = false;
    /*
     * Set up our audio sample buffer(libmodplug processes the MOD file
     * and fills this with sample data).
     *
     * For proper error checking, this should check that BUFFERSIZE is
     * greater than the minbuffer size the audio system reports in the
     * contructors...
     */
    short[] mBuffer;
    try {
      mBuffer = new short[BUFFERSIZE];
    } catch (OutOfMemoryError oome) {
      // Auto-generated catch block.
      oome.printStackTrace();
      mBuffer = null;
    }

    if (startPaused) {
      mPaused    = true;
      mPausedWas = true;
    }
    else {
      mPaused    = false;
      mPausedWas = false;
    }

    if ((mMyTrack != null) && (mBuffer != null)) {
      boolean startedPlaying = false;
      while (mRunning && !startedPlaying) {
        try {
          mMyTrack.play();
          startedPlaying = true;
        } catch (IllegalStateException ise) {
          /*
           * The audio track isn't initialized yet.  Wait a short
           * duration, then try again.
           */
          startedPlaying = false;
          synchronized(this) {
            try {
              sleep(20);
            } catch (InterruptedException ie) {
              /*
               * This is expected behavior.
               */
            }
          }
        }
      }
    }
    else {
      mRunning = false;
    }

    /*
     * Main play loop.
     */
    while (mRunning) {
      while (!mPaused) {
        /*
         * To prevent unwanted playback of prior audio track buffer
         * data, only unpause the audio track after sufficient time has
         * elapsed to permit the audio stream to flush the previous
         * audio stream buffer if the audio track was flushed.  Thus
         * playback is resumed here where the audio track control timing
         * is managed correctly.
         */
        if (mRunning && !mPaused && mPausedWas) {
          mPausedWas = false;
          if (mFlushed) {
            try {
              sleep(200);
            } catch (InterruptedException ie) {
              /*
               * This is expected behavior.
               */
            }
          }
          mFlushed = false;
          // The track's play position starts from 0 again after a
          // stop or flush.
          mFramesWritten = 0;
          unPause();
        }

        /*
         * Pre-load another packet.
         */
        synchronized(sRDlock) {
          if (mRunning && !mPaused && mLoadOk) {
            if (mAdlib) {
              // True once each time the song ends and starts again.
              songFinished = AdLib_JGetSoundData(mBuffer, BUFFERSIZE);
            }
            else {
              ModPlug_JGetSoundData(mBuffer, BUFFERSIZE);

              if (ModPlug_CheckPatternChange()) {
                patternChange = true;
              }

              checkSongCompleted();
            }
          }
        }

        /*
         * Pass a packet of sound sample data to the audio track
         * (blocks until audio track can accept the new data).
         */
        if (mRunning && !mPaused) {
          findBassHits(mBuffer);
          int written = mMyTrack.write(mBuffer, 0, BUFFERSIZE);
          if (written > 0) {
            mFramesWritten += written / 2;   // stereo
            publishBassHits(written / 2);
          }
        }

        /*
         * Send player events.
         */
        synchronized(this) {
          if (!playerStarted) {
            playerStarted = true;
            if (mPlayerListener != null) {
              mPlayerListener.onPlayerEvent(eventEnum.PLAYER_STARTED);
            }
          }

          if (patternChange) {
            patternChange = false;
            if (mPlayerListener != null) {
              mPlayerListener.onPlayerEvent(eventEnum.PATTERN_CHANGE);
            }
          }

          if (songFinished && !songFinishedWas) {
            if (mPlayerListener != null) {
              mPlayerListener.onPlayerEvent(eventEnum.SONG_COMPLETED);
            }
          }
          songFinishedWas = songFinished;
        }
      }

      /*
       * Wait until notify() is called.
       */
      synchronized(this) {
        if (mRunning && mPaused) {
          try {
            wait();
          } catch (InterruptedException ie) {
            /*
             * This is expected behavior.
             */
          }
        }
      }
    }

    cleanUp();
  }

  /**
   * @return <code>true</code> if the last song handed to the native
   * player was recognized and loaded.
   */
  public boolean isLoadOk() {
    return mLoadOk;
  }

  /**
   * Set the file size of the MOD/XM song.
   */
  public void setModSize(int modsize) {
    mModsize = modsize;
  }

  /**
   * A stereo 16-bit streaming track for game music (it follows the media
   * volume, as the old STREAM_MUSIC tracks did).  Replaces the
   * deprecated <code>AudioTrack(streamType, ...)</code> constructor.
   */
  private static AudioTrack newTrack(int rate, int bufferBytes) {
    return new AudioTrack.Builder()
        .setAudioAttributes(new android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_GAME)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
            .build())
        .setAudioFormat(new AudioFormat.Builder()
            .setSampleRate(rate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build())
        // Room for two of our sound packets (about half a second), not
        // just Android's minimum: the next packet is made while the
        // track plays, and slower songs (AdLib FM emulation) underran
        // the minimum buffer and stuttered.
        .setBufferSizeInBytes(Math.max(bufferBytes, 2 * BUFFERSIZE * 2))
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build();
  }

  /**
   * Sets playback volume for the MOD/XM player.
   * @param vol - An integer from 0 (sound off) to 255 (full volume).
   */
  public void setVolume(int vol) {
    vol = vol>>5;
    if (vol>7) vol = 7;
    if (vol<0) vol = 0;
    mMyTrack.setVolume(sVolume_floats[vol]);
  }

  /**
   * Sets playback volume for the MOD/XM player.
   * @param vol - A floating point number from 0.0f (sound off) to 1.0f
   * (full volume).
   */
  public void setVolume(float vol) {
    if (vol>1.0f) vol = 1.0f;
    if (vol<0) vol = 0;
    mMyTrack.setVolume(vol);
  }

  /**
   * This method sets the player startup mode.
   * @param flag - If this is set to true, then the player will start up
   * paused and will have to be unpaused to start playing.  If this is
   * set to false, then the player will immediately begin playing when
   * it is started.
   */
  public void startPaused(boolean flag) {
    /*
     * Set before calling the thread's start() method.  This will cause
     * it to start in paused mode.
     */
    startPaused = flag;
  }

  /**
   * This stops the current song if it is playing, and stops the thread.
   * <p>Typically the player should then be <code>join()</code>ed to
   * completely remove the thread from the application's Android
   * process, and also call <code>closeLibModPlug()</code> to close
   * the native player library and de-allocate all resources it used.
   */
  public void stopThread() {
    /*
     * Music playback must be paused before stopping the thread.  Force
     * a flush of the audio data to immediately stop audio playback.
     */
    pausePlay(true);

    /*
     * Stops the music player thread (see run() above).
     */
    mRunning = false;

    /*
     * Interrupt the thread if it is sleeping or waiting.
     */
    synchronized(this) {
      this.interrupt();
    }
  }

  /**
   * Unload the current MOD from libmodplug, but make sure to wait
   * until any <code>GetSoundData()</code> call in the player thread has
   * finished.  <p>Unload MOD/XM data previously loaded into the native
   * player library.
   */
  public void unLoadMod() {
    /*
     * Since this can/will be called from the UI thread, need to synch
     * and not have a call into libmodplug unloading the file, while a
     * call to GetModData() is also executing in the player thread (see
     * run() above).
     */
    synchronized(sRDlock) {
      mLoadOk = false;
      mAdlib  = false;
      ModPlug_JUnload();
      AdLib_JUnload();
    }
  }

  /**
   * Resumes playback of the current song.
   * @return <code>true</code> if the song was successfully unpaused.
   */
  private boolean unPause() {
    boolean unPaused = false;
    if (mMyTrack != null)
    {
      try {
        mMyTrack.play();
        unPaused = true;
      } catch (IllegalStateException ise) {
        /*
         * This is a spurious exception, with the only drawback being
         * that audio will remain stopped.  Nothing to do here but
         * continue gracefully and wait for the next attempt.
         */
      }
    }
    return unPaused;
  }

  private static void clearBassHits() {
    synchronized(sBassLock) {
      sBassCount = 0;
    }
  }

  /**
   * Copy the latest bass hits (when each is heard, in
   * <code>System.nanoTime()</code>, and its strength), newest first.
   * @return how many were copied.
   */
  public static int bassHits(long[] at, float[] level) {
    synchronized(sBassLock) {
      int n = Math.min(Math.min(at.length, level.length), sBassCount);
      for (int i = 0; i < n; i++) {
        int k = (sBassNext - 1 - i + BASS_HITS) % BASS_HITS;
        at[i]    = sBassAt[k];
        level[i] = sBassLevel[k];
      }
      return n;
    }
  }

  /**
   * Find the bass hits in the packet about to be played: low-pass the
   * sound, measure its energy every 5 ms, and mark a hit where it jumps
   * well above its recent average (and not too soon after the last).
   */
  private void findBassHits(short[] buffer) {
    mBassHitCount = 0;
    if (mRate <= 0) {
      return;
    }
    double a         = 1. - Math.exp(-2. * Math.PI * BASS_CUTOFF_HZ / mRate);
    int    window    = Math.max(32, mRate / 200);
    long   gapFrames = (BASS_GAP_NANOS * mRate) / 1000000000L;
    int    frames    = BUFFERSIZE / 2;
    double sum       = 0;
    int    inWin     = 0;
    for (int f = 0; f < frames; f++) {
      double x = (buffer[2 * f] + buffer[(2 * f) + 1]) * (0.5 / 32768.);
      mBassLp1 += a * (x - mBassLp1);
      mBassLp2 += a * (mBassLp1 - mBassLp2);
      mBassLp3 += a * (mBassLp2 - mBassLp3);
      mBassLp4 += a * (mBassLp3 - mBassLp4);
      sum += mBassLp4 * mBassLp4;
      if (++inWin < window) {
        continue;
      }
      double e = sum / window;
      sum   = 0;
      inWin = 0;
      mBassWindows++;
      if (((mBassWindows * window) >= gapFrames) && (e > 1e-6) &&
          (e > mBassAvg * BASS_RISE) && (e > mBassPrev * 1.2) &&
          (mBassHitCount < mBassHitFrame.length)) {
        double ratio = e / Math.max(mBassAvg, 1e-9);
        mBassHitFrame[mBassHitCount] = f;
        mBassHitLevel[mBassHitCount] = (float) Math.max(0.4, Math.min(1.,
            0.4 + (0.6 * Math.log(ratio / BASS_RISE) / Math.log(6.))));
        mBassHitCount++;
        mBassWindows = 0;
      }
      mBassPrev = e;
      mBassAvg  = (mBassAvg * 0.985) + (e * 0.015);   // about 1/3 s
    }
  }

  /**
   * After the packet is written: record its bass hits with the time
   * each will be heard (the frames still queued in the audio track,
   * plus the phone's own delay).
   */
  private void publishBassHits(int frames) {
    if ((mBassHitCount == 0) || (mRate <= 0)) {
      return;
    }
    long pending;
    try {
      long head = mMyTrack.getPlaybackHeadPosition() & 0xFFFFFFFFL;
      pending = Math.max(0, Math.min(mRate * 2L, mFramesWritten - head));
    } catch (RuntimeException e) {
      pending = frames;
    }
    long now = System.nanoTime() +
        (playingOnBluetooth() ? BLUETOOTH_LATENCY_NANOS : 0);
    synchronized(sBassLock) {
      for (int i = 0; i < mBassHitCount; i++) {
        // The packet's last frame is the last one queued.
        long ahead = Math.max(0, pending - (frames - mBassHitFrame[i]));
        sBassAt[sBassNext]    = now + ((ahead * 1000000000L) / mRate) +
                                OUTPUT_LATENCY_NANOS;
        sBassLevel[sBassNext] = mBassHitLevel[i];
        sBassNext  = (sBassNext + 1) % BASS_HITS;
        sBassCount = Math.min(BASS_HITS, sBassCount + 1);
      }
    }
  }

  /**
   * Resumes playback of the current song.
   */
  public void unPausePlay() {
    mPaused = false;

    synchronized(this) {
      this.notify();
    }
  }

  /**
   * EXPERIMENTAL: Change patterns in a song (playing in PATTERN LOOP
   * mode). Waits for the currently playing pattern to finish.
   * @param newpattern - The new song pattern to start playing
   * (repeating) in PATTERN LOOP mode.
   */
  public void changePattern(int newpattern) {
    ModPlug_ChangePattern(newpattern);
  }

  /**
   * EXPERIMENTAL: Get the current order
   * @return the order.
   */
  public int getCurrentOrder() {
    return ModPlug_GetCurrentOrder();
  }

  /**
   * EXPERIMENTAL: Get the current pattern
   * @return the pattern.
   */
  public int getCurrentPattern() {
    return ModPlug_GetCurrentPattern();
  }

  /**
   * EXPERIMENTAL: Get the current "position" in song
   * @return the position.
   */
  public int getCurrentPos() {
    return ModPlug_GetCurrentPos();
  }

  /**
   * EXPERIMENTAL: Get the current row in the pattern
   * @return the row.
   */
  public int getCurrentRow() {
    return ModPlug_GetCurrentRow();
  }

  /**
   * EXPERIMENTAL: Get the maximum "position" in song
   * @return the maximum position.
   */
  public int getMaxPos() {
    return ModPlug_GetMaxPos();
  }

  /**
   * EXPERIMENTAL: Get the default tempo from the song's header.
   * @return the tempo.
   */
  public int getSongDefaultTempo() {
    return ModPlug_GetNativeTempo();
  }

  /**
   * EXPERIMENTAL: Modify the song's tempo (+ or -) by <code>mt</code>.
   * @param mt - Modifier for the song's "native" tempo (positive values
   * to increase tempo, negative values to decrease tempo).
   */
  public void modifyTempo(int mt) {
    ModPlug_ChangeTempo(mt);
  }

  /**
   * EXPERIMENTAL: Change song to PATTERN LOOP mode, repeating
   * <code>pattern</code>.
   * @param pattern - The song pattern to start playing(repeating) in
   * PATTERN LOOP mode.
   */
  public void repeatPattern(int pattern) {
    ModPlug_RepeatPattern(pattern);
  }

  /**
   * EXPERIMENTAL: set the current pattern (pattern is changed but
   * plays from current row in pattern).
   * @param pattern - The new pattern to start playing immediately.
   */
  public void setCurrentPattern(int pattern) {
    ModPlug_SetCurrentPattern(pattern);
  }

  /**
   * EXPERIMENTAL: Set log printing flag.
   * @param flag - <code>true</code> to start printing debug information
   * to log output, <code>false</code> to stop.
   */
  public void setLogOutput(boolean flag) {
    ModPlug_LogOutput(flag);
  }

  /**
   * EXPERIMENTAL method to loop song the specified number of times.
   * @param number - The number of times to loop (-1 = forever).
   */
  public void setLoopCount(int loopcount) {
    ModPlug_SetLoopCount(loopcount);
  }

  /**
   * EXPERIMENTAL: set the next pattern to play after current pattern
   * finishes.
   * @param pattern - The new pattern to start playing after the current
   * pattern finishes playing.
   */
  public void setNextPattern(int pattern) {
    ModPlug_SetNextPattern(pattern);
  }

  /**
   * EXPERIMENTAL method to set song to PATTERN LOOP mode, repeating
   * any pattern playing or subsequently set via
   * <code>changePattern()</code>.
   * @param flag - <code>true</code> to set PATTERN LOOP mode,
   * <code>false</code> to turn off PATTERN LOOP mode.
   */
  public void setPatternLoopMode(boolean flag) {
    ModPlug_SetPatternLoopMode(flag);
  }

  /**
   * EXPERIMENTAL method to loop song in a group of patterns.
   * @param from - Start of pattern range to play in loop.
   * @param to - End of pattern range to play in loop.
   * @param when - A constant flag (PATTERN_CHANGE_IMMEDIATE,
   * PATTERN_CHANGE_AFTER_CURRENT, PATTERN_CHANGE_AFTER_GROUP) to signal
   * when the new pattern range should take effect.
   */
  public void setPatternLoopRange(int from, int to, int when) {
    ModPlug_SetPatternLoopRange(from, to, when);
  }

  /**
   * EXPERIMENTAL: Set the song's tempo to <code>tempo</code>.
   * @param tempo - The tempo for the song (overrides song's "native"
   * tempo).
   */
  public void setTempo(int tempo) {
    ModPlug_SetTempo(tempo);
  }

  /*
   * Native methods in our JNI libmodplug stub code.
   */
  public native boolean ModPlug_CloseDown();
  public native boolean ModPlug_Init(int rate);

  /*
   * The AdLib engine (adlib_jni.cpp): AdLib Visual Composer songs (.ROL)
   * with their instrument bank (.BNK).
   */
  public native void    AdLib_Init(int rate);
  public native boolean AdLib_JLoad(byte[] rol, byte[] bnk);
  public native boolean AdLib_JGetSoundData(short[] sndbuffer, int datasize);
  public native void    AdLib_JUnload();
  public native String  AdLib_JGetName();
  public native String  ModPlug_JGetName();
  public native int     ModPlug_JGetSoundData(short[] sndbuffer, int datasize);
  public native boolean ModPlug_JLoad(byte[] buffer, int size);
  public native int     ModPlug_JNumChannels();
  public native boolean ModPlug_JUnload();

  /*
   * HACKS ;-).
   */
  public native void ModPlug_ChangeTempo(int tempotweak);
  public native void ModPlug_ChangePattern(int newpattern);
  public native void ModPlug_RepeatPattern(int pattern);
  public native void ModPlug_SetCurrentPattern(int pattern);
  public native void ModPlug_SetLoopCount(int loopcount);
  public native void ModPlug_SetNextPattern(int pattern);
  public native void ModPlug_SetPatternLoopMode(boolean flag);
  public native void ModPlug_SetPatternLoopRange(int from, int to, int when);
  public native void ModPlug_SetTempo(int tempo); 

  /*
   * More info.
   */
  public native boolean ModPlug_CheckPatternChange();
  public native int     ModPlug_GetCurrentOrder();
  public native int     ModPlug_GetCurrentPattern();
  public native int     ModPlug_GetCurrentPos();
  public native int     ModPlug_GetCurrentRow();
  public native int     ModPlug_GetMaxPos();
  public native int     ModPlug_GetNativeTempo();

  /*
   * Log output.
   */
  public native void ModPlug_LogOutput(boolean flag);
}
