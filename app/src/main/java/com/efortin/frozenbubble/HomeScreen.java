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

package com.efortin.frozenbubble;

import org.jfedor.frozenbubble.FrozenBubble;
import org.jfedor.frozenbubble.GameView;
import org.jfedor.frozenbubble.R;
import org.jfedor.frozenbubble.SoundManager;

import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothDevice;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.SharedPreferences.Editor;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.RelativeLayout;
import android.widget.RelativeLayout.LayoutParams;

import com.peculiargames.andmodplug.PlayerThread;

public class HomeScreen extends Activity {
  /*
   * Provide unique IDs for the views associated with the relative
   * layout.  These are used to define relative view layout positions
   * with respect to other views in the layout.
   *
   * These IDs are generated automatically if using an XML layout, but
   * this object implements a RelativeLayout that is constructed purely
   * programmatically.
   */
  private final static int SCREEN_ID = 100;
  private final static int BACK_ID   = 101;
  private final static int BTN1_ID   = 102;
  private final static int BTN2_ID   = 103;
  private final static int BTN3_ID   = 104;
  private final static int BTN4_ID   = 105;
  private final static int BTN5_ID   = 106;
  private final static int BTN6_ID   = 107;
  private final static int BTN7_ID   = 108;
  private final static int BTN8_ID   = 109;
  private final static int BTN9_ID   = 110;
  private final static int BTN10_ID  = 111;
  private final static int BTN11_ID  = 112;
  private final static int BTN12_ID  = 113;
  private final static int BTN13_ID  = 114;
  private final static int BTN14_ID  = 115;  // Exit / Back
  private final static int BTN15_ID  = 116;  // High Scores
  private final static int BTN16_ID  = 117;  // Help
  private final static int BTN17_ID  = 118;  // Daily Puzzle
  private final static int BTN18_ID  = 119;  // the main menu's grid

  private static int buttonSelPage1 = BTN1_ID;
  private static int buttonSelPage2 = BTN5_ID;
  private static int buttonSelPage3 = BTN9_ID;
  private static int buttonSelPage4 = BTN11_ID;
  private static int pageSelected   = 1;

  private boolean        finished      = false;
  private boolean        homeShown     = false;
  private boolean        playerSave    = false;
  private BackdropImageView myImageView = null;
  private RelativeLayout myLayout      = null;
  private ModPlayer      myModPlayer   = null;
  /*
   * The menu music keeps playing while the player moves between the
   * home screen, Help & About and Options, and pauses only when none of
   * them is showing (Home key, another app, screen off, or Credits,
   * which plays its own song).  See watchMenuMusic().
   */
  private android.app.Application.ActivityLifecycleCallbacks menuMusicWatch;
  private int menuScreensStarted = 0;
  private SharedPreferences.OnSharedPreferenceChangeListener musicPrefWatch;
  private Preferences    myPreferences = null;
  private SoundManager   mSoundManager = null;
  private Thread         splashThread  = null;

  /**
   * The last button of each menu page, in the same bubble style as the
   * others: Exit on the main menu (closes the game), Back on the 2
   * Player pages (returns to the previous page).  It does the same as
   * the phone's Back.  (This replaces a round arrow button in the
   * corner.)
   * @param belowId - the button it goes under.
   */
  private void addExitOrBackButton(int belowId) {
    Button button = new Button(this);
    button.setText((pageSelected <= 1) ? R.string.exit : R.string.back);
    MenuButtons.style(button);
    button.setId(BTN14_ID);
    button.setFocusable(true);
    button.setFocusableInTouchMode(true);
    button.setOnClickListener(v -> {
      mSoundManager.playSound("stick", R.raw.stick);
      backKeyPress();
    });
    button.setOnTouchListener((v, event) -> {
      // Take focus on touch so the first tap also clicks.
      if (event.getAction() == MotionEvent.ACTION_DOWN)
        v.requestFocus();
      return false;
    });
    LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                           LayoutParams.WRAP_CONTENT);
    params.addRule(RelativeLayout.CENTER_IN_PARENT);
    params.addRule(RelativeLayout.BELOW, belowId);
    params.topMargin    = 15;
    params.bottomMargin = 15;
    myLayout.addView(button, params);
  }

  /**
   * Given that we are using a relative layout for the home screen in
   * order to display the background image and various buttons, this
   * function adds the buttons to the layout to provide game options to
   * the player.
   * <p>The buttons are defined in relation to one another so that when
   * using keys to navigate the buttons, the appropriate button will be
   * highlighted.
   */
  private void addGameExtrasButtons() {
    /*
     * Construct the options button.
     */
    Button optionsButton = new Button(this);
    optionsButton.setOnClickListener(new Button.OnClickListener(){
      public void onClick(View v){
        buttonSelPage4 = BTN12_ID;
        mSoundManager.playSound("stick", R.raw.stick);
        /*
         * Process the button tap and start the preferences activity.
         */
        startPreferencesScreen();
      }
    });
    optionsButton.setOnTouchListener(new Button.OnTouchListener(){
      public boolean onTouch(View v, MotionEvent event){
        boolean result = false;
        switch (event.getAction()) {
          case MotionEvent.ACTION_DOWN:
            v.requestFocus();
            break;
          case MotionEvent.ACTION_UP:
            result = v.performClick();
            break;
          default:
            break;
        }
        return result;
      }
    });
    optionsButton.setText(R.string.options);
    optionsButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
    optionsButton.setWidth((int) (optionsButton.getTextSize() * 9));
    optionsButton.setTypeface(null, Typeface.BOLD);
    optionsButton.setHorizontalFadingEdgeEnabled(true);
    optionsButton.setFadingEdgeLength(5);
    MenuButtons.bubble(optionsButton);
    optionsButton.setId(BTN12_ID);
    optionsButton.setFocusable(true);
    optionsButton.setFocusableInTouchMode(true);
    LayoutParams myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                             LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.topMargin    = 15;
    myParams.bottomMargin = 15;
    /*
     * Add view to layout.
     */
    myLayout.addView(optionsButton, myParams);
    /*
     * Construct the continue button.
     */
    Button continueButton = new Button(this);
    continueButton.setOnClickListener(new Button.OnClickListener(){
      public void onClick(View v){
        buttonSelPage4 = BTN11_ID;
        mSoundManager.playSound("stick", R.raw.stick);
        /*
         * Process the button tap and load the saved game.
         */
        startFrozenBubble(VirtualInput.PLAYER1, 1,
                          FrozenBubble.HUMAN,
                          FrozenBubble.LOCALE_LOCAL, false, true);
      }
    });
    continueButton.setOnTouchListener(new Button.OnTouchListener(){
      public boolean onTouch(View v, MotionEvent event){
        boolean result = false;
        switch (event.getAction()) {
          case MotionEvent.ACTION_DOWN:
            v.requestFocus();
            break;
          case MotionEvent.ACTION_UP:
            result = v.performClick();
            break;
          default:
            break;
        }
        return result;
      }
    });
    continueButton.setText(R.string.home_saved_game);
    continueButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
    continueButton.setWidth((int) (continueButton.getTextSize() * 9));
    continueButton.setTypeface(null, Typeface.BOLD);
    continueButton.setHorizontalFadingEdgeEnabled(true);
    continueButton.setFadingEdgeLength(5);
    MenuButtons.bubble(continueButton);
    continueButton.setId(BTN11_ID);
    continueButton.setFocusable(true);
    continueButton.setFocusableInTouchMode(true);
    continueButton.setEnabled(playerSave);
    myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.addRule(RelativeLayout.ABOVE, optionsButton.getId());
    myParams.topMargin    = 15;
    myParams.bottomMargin = 15;
    /*
     * Add view to layout.
     */
    myLayout.addView(continueButton, myParams);
  }

  /**
   * Given that we are using a relative layout for the home screen in
   * order to display the background image and various buttons, this
   * function adds the buttons to the layout to provide game options to
   * the player.
   * <p>The buttons are defined in relation to one another so that when
   * using keys to navigate the buttons, the appropriate button will be
   * highlighted.
   */
  private void addHomeButtons() {
    /*
     * Construct the 2 player game button.
     */
    Button start2pGameButton = new Button(this);
    start2pGameButton.setOnClickListener(new Button.OnClickListener(){
      public void onClick(View v){
        buttonSelPage1 = BTN3_ID;
        mSoundManager.playSound("stick", R.raw.stick);
        /*
         * Display the 2 player mode buttons page.
         */
        startOrAskToContinue(FrozenBubble.SAVED_MODE_2PLAYER, () ->
            displayPage(2));
      }
    });
    start2pGameButton.setOnTouchListener(new Button.OnTouchListener(){
      public boolean onTouch(View v, MotionEvent event){
        if (event.getAction() == MotionEvent.ACTION_DOWN)
          v.requestFocus();
        return false;
      }
    });
    start2pGameButton.setText(R.string.home_2player);
    start2pGameButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
    start2pGameButton.setWidth((int) (start2pGameButton.getTextSize() * 9));
    start2pGameButton.setTypeface(null, Typeface.BOLD);
    start2pGameButton.setHorizontalFadingEdgeEnabled(true);
    start2pGameButton.setFadingEdgeLength(5);
    MenuButtons.bubble(start2pGameButton);
    start2pGameButton.setId(BTN3_ID);
    start2pGameButton.setFocusable(true);
    start2pGameButton.setFocusableInTouchMode(true);
    LayoutParams myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                             LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.topMargin = 15;
    myParams.bottomMargin = 15;
    /*
     * Add view to layout.
     */
    myLayout.addView(start2pGameButton, myParams);
    /*
     * The Daily Puzzle button, with a gold dot until today's is solved.
     */
    Button dailyButton = new Button(this);
    dailyButton.setOnClickListener(v -> {
      buttonSelPage1 = BTN17_ID;
      mSoundManager.playSound("stick", R.raw.stick);
      startDailyPuzzle();
    });
    dailyButton.setOnTouchListener((v, event) -> {
      if (event.getAction() == MotionEvent.ACTION_DOWN)
        v.requestFocus();
      return false;
    });
    // Its badge (today's date, or a check once solved) is added with
    // the menu grid: see arrangeHomeGrid().
    dailyButton.setText(R.string.home_daily);
    dailyButton.setContentDescription(getString(DailyPuzzle.doneToday(this) ?
        R.string.home_daily_done : R.string.home_daily_new));
    dailyButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
    dailyButton.setSingleLine(true);
    dailyButton.setWidth((int) (dailyButton.getTextSize() * 9));
    dailyButton.setTypeface(null, Typeface.BOLD);
    dailyButton.setHorizontalFadingEdgeEnabled(true);
    dailyButton.setFadingEdgeLength(5);
    MenuButtons.bubble(dailyButton);
    dailyButton.setId(BTN17_ID);
    dailyButton.setFocusable(true);
    dailyButton.setFocusableInTouchMode(true);
    myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.addRule(RelativeLayout.ABOVE, start2pGameButton.getId());
    myParams.topMargin = 15;
    myParams.bottomMargin = 15;
    myLayout.addView(dailyButton, myParams);
    /*
     * Construct the 1 player game button.
     */
    Button start1pGameButton = new Button(this);
    start1pGameButton.setOnClickListener(new Button.OnClickListener(){
      public void onClick(View v){
        buttonSelPage1 = BTN2_ID;
        mSoundManager.playSound("stick", R.raw.stick);
        /*
         * Puzzle menu: Continue (with a save), New Game, Choose Level.
         */
        showPuzzleMenu();
      }
    });
    start1pGameButton.setOnTouchListener(new Button.OnTouchListener(){
      public boolean onTouch(View v, MotionEvent event){
        if (event.getAction() == MotionEvent.ACTION_DOWN)
          v.requestFocus();
        return false;
      }
    });
    start1pGameButton.setText(R.string.home_puzzle);
    start1pGameButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
    start1pGameButton.setWidth((int) (start1pGameButton.getTextSize() * 9));
    start1pGameButton.setTypeface(null, Typeface.BOLD);
    start1pGameButton.setHorizontalFadingEdgeEnabled(true);
    start1pGameButton.setFadingEdgeLength(5);
    MenuButtons.bubble(start1pGameButton);
    start1pGameButton.setId(BTN2_ID);
    start1pGameButton.setFocusable(true);
    start1pGameButton.setFocusableInTouchMode(true);
    myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.addRule(RelativeLayout.ABOVE, BTN17_ID);   // the Daily Puzzle
    myParams.topMargin = 15;
    myParams.bottomMargin = 15;
    /*
     * Add view to layout.
     */
    myLayout.addView(start1pGameButton, myParams);
    /*
     * Construct the 1 player arcade game button.
     */
    Button startArcadeGameButton = new Button(this);
    startArcadeGameButton.setOnClickListener(new Button.OnClickListener(){
      public void onClick(View v){
        buttonSelPage1 = BTN1_ID;
        mSoundManager.playSound("stick", R.raw.stick);
        /*
         * Start an Arcade game, or ask whether to continue the saved one.
         */
        startOrAskToContinue(FrozenBubble.SAVED_MODE_ARCADE,
                             () -> showArcadeDifficultyMenu());
      }
    });
    startArcadeGameButton.setOnTouchListener(new Button.OnTouchListener(){
      public boolean onTouch(View v, MotionEvent event){
        if (event.getAction() == MotionEvent.ACTION_DOWN)
          v.requestFocus();
        return false;
      }
    });
    startArcadeGameButton.setText(R.string.home_arcade);
    startArcadeGameButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
    startArcadeGameButton.setWidth((int) (startArcadeGameButton.getTextSize() * 9));
    startArcadeGameButton.setTypeface(null, Typeface.BOLD);
    startArcadeGameButton.setHorizontalFadingEdgeEnabled(true);
    startArcadeGameButton.setFadingEdgeLength(5);
    MenuButtons.bubble(startArcadeGameButton);
    startArcadeGameButton.setId(BTN1_ID);
    startArcadeGameButton.setFocusable(true);
    startArcadeGameButton.setFocusableInTouchMode(true);
    myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.addRule(RelativeLayout.ABOVE, start1pGameButton.getId());
    myParams.topMargin = 15;
    myParams.bottomMargin = 15;
    /*
     * Add view to layout.
     */
    myLayout.addView(startArcadeGameButton, myParams);
    /*
     * Construct the high scores button.
     */
    Button highScoresButton = new Button(this);
    highScoresButton.setText(R.string.high_scores);
    MenuButtons.style(highScoresButton);
    highScoresButton.setId(BTN15_ID);
    highScoresButton.setFocusable(true);
    highScoresButton.setFocusableInTouchMode(true);
    highScoresButton.setOnClickListener(v -> {
      buttonSelPage1 = BTN15_ID;
      mSoundManager.playSound("stick", R.raw.stick);
      new HighScores(this, () -> mSoundManager.playSound("stick", R.raw.stick),
                     this::showOverDimmedMenu).show(null);
    });
    highScoresButton.setOnTouchListener((v, event) -> {
      // Take focus on touch so the first tap also clicks.
      if (event.getAction() == MotionEvent.ACTION_DOWN)
        v.requestFocus();
      return false;
    });
    myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.addRule(RelativeLayout.BELOW, start2pGameButton.getId());
    myParams.topMargin = 15;
    myParams.bottomMargin = 15;
    myLayout.addView(highScoresButton, myParams);
    /*
     * Construct the game extras button.
     */
    Button gameExtrasButton = new Button(this);
    gameExtrasButton.setOnClickListener(new Button.OnClickListener(){
      public void onClick(View v){
        buttonSelPage1 = BTN4_ID;
        mSoundManager.playSound("stick", R.raw.stick);
        /*
         * Open the options screen.  (This used to open an Extras page
         * holding Options and Saved Game; saved games are now resumed
         * with Continue at the top of this menu.)
         */
        startPreferencesScreen();
      }
    });
    gameExtrasButton.setOnTouchListener(new Button.OnTouchListener(){
      public boolean onTouch(View v, MotionEvent event){
        if (event.getAction() == MotionEvent.ACTION_DOWN)
          v.requestFocus();
        return false;
      }
    });
    gameExtrasButton.setText(R.string.options);
    gameExtrasButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
    gameExtrasButton.setWidth((int) (gameExtrasButton.getTextSize() * 9));
    gameExtrasButton.setTypeface(null, Typeface.BOLD);
    gameExtrasButton.setHorizontalFadingEdgeEnabled(true);
    gameExtrasButton.setFadingEdgeLength(5);
    MenuButtons.bubble(gameExtrasButton);
    gameExtrasButton.setId(BTN4_ID);
    gameExtrasButton.setFocusable(true);
    gameExtrasButton.setFocusableInTouchMode(true);
    myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.addRule(RelativeLayout.BELOW, BTN15_ID);
    myParams.topMargin = 15;
    myParams.bottomMargin = 15;
    /*
     * Add view to layout.
     */
    myLayout.addView(gameExtrasButton, myParams);
    /*
     * Help: how to play, the modes, scoring, the options, and About
     * (with the Credits).
     */
    Button helpButton = new Button(this);
    helpButton.setText(R.string.help_about_button);
    MenuButtons.style(helpButton);
    helpButton.setId(BTN16_ID);
    helpButton.setFocusable(true);
    helpButton.setFocusableInTouchMode(true);
    helpButton.setOnClickListener(v -> {
      buttonSelPage1 = BTN16_ID;
      mSoundManager.playSound("stick", R.raw.stick);
      startActivity(new Intent(this, HelpActivity.class));
    });
    helpButton.setOnTouchListener((v, event) -> {
      // Take focus on touch so the first tap also clicks.
      if (event.getAction() == MotionEvent.ACTION_DOWN)
        v.requestFocus();
      return false;
    });
    myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.addRule(RelativeLayout.BELOW, BTN4_ID);
    myParams.topMargin = 15;
    myParams.bottomMargin = 15;
    myLayout.addView(helpButton, myParams);
    addExitOrBackButton(helpButton.getId());
    arrangeHomeGrid();
    /*
     * With a saved game, offer to continue it at the top of the menu.
     */
    // Saved games are offered by each mode's button (see
    // startOrAskToContinue()), not by a separate Continue button.
  }

  /**
   * The main menu in two columns, four rows:
   * <pre>
   *   Arcade        2 Player
   *   Puzzle        Daily Puzzle
   *   High Scores   Help &amp; About
   *   Options       Exit
   * </pre>
   * The buttons are made as before (with their ids, so key navigation
   * and the remembered button still work), then moved into a grid
   * centred on the screen.
   */
  /**
   * The Daily Puzzle button with its badge on the top right corner: one
   * of the game's yellow bubbles with today's date while today's puzzle
   * is waiting, a green check once it is solved.
   */
  private View withDailyBadge(Button button) {
    float dp   = getResources().getDisplayMetrics().density;
    int   size = (int) (30 * dp);
    FrameLayout cell = new FrameLayout(this);
    cell.setClipChildren(false);
    cell.setClipToPadding(false);
    cell.addView(button, new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.WRAP_CONTENT));
    View badge;
    if (DailyPuzzle.doneToday(this)) {
      TextView check = new TextView(this);
      check.setText("\u2713");
      check.setTextColor(0xFFFFFFFF);
      check.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
      check.setTypeface(null, Typeface.BOLD);
      check.setGravity(Gravity.CENTER);
      android.graphics.drawable.GradientDrawable disc =
          new android.graphics.drawable.GradientDrawable();
      disc.setShape(android.graphics.drawable.GradientDrawable.OVAL);
      disc.setColor(0xFF2FB24C);
      disc.setStroke((int) (2 * dp), 0xFFFFFFFF);
      check.setBackground(disc);
      size = (int) (26 * dp);
      badge = check;
    }
    else {
      FrameLayout bubble = new FrameLayout(this);
      ImageView art = new ImageView(this);
      art.setImageResource(R.drawable.bubble_5_hd);   // yellow
      art.setScaleType(ImageView.ScaleType.FIT_CENTER);
      bubble.addView(art, new FrameLayout.LayoutParams(
          FrameLayout.LayoutParams.MATCH_PARENT,
          FrameLayout.LayoutParams.MATCH_PARENT));
      TextView day = new TextView(this);
      day.setText(Integer.toString(java.util.Calendar.getInstance()
          .get(java.util.Calendar.DAY_OF_MONTH)));
      day.setTextColor(0xFF5A2800);
      day.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
      day.setTypeface(null, Typeface.BOLD);
      day.setGravity(Gravity.CENTER);
      bubble.addView(day, new FrameLayout.LayoutParams(
          FrameLayout.LayoutParams.MATCH_PARENT,
          FrameLayout.LayoutParams.MATCH_PARENT));
      badge = bubble;
    }
    // The button's description says the same, so for screen readers the
    // badge is decoration; taps go to the button.
    badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    badge.setClickable(false);
    badge.setFocusable(false);
    cell.addView(badge, new FrameLayout.LayoutParams(size, size,
        Gravity.TOP | Gravity.END));
    final float overX = size * 0.3f;
    final float overY = -size * 0.35f;
    badge.setTranslationX(overX);
    badge.setTranslationY(overY);
    // Above the button (which has its own elevation when pressed).
    badge.setElevation(8 * dp);
    // The badge hangs over the button's corner; on narrow or inset
    // screens that corner can be close to the edge, so after each
    // layout pull it back in to stay fully on screen.
    final View badgeView = badge;
    final int  edge      = (int) (4 * dp);
    final android.view.ViewTreeObserver.OnGlobalLayoutListener keepIn =
        () -> keepBadgeOnScreen(badgeView, overX, overY, edge);
    badge.addOnAttachStateChangeListener(
        new View.OnAttachStateChangeListener() {
          @Override
          public void onViewAttachedToWindow(View v) {
            v.getViewTreeObserver().addOnGlobalLayoutListener(keepIn);
          }
          @Override
          public void onViewDetachedFromWindow(View v) {
            v.getViewTreeObserver().removeOnGlobalLayoutListener(keepIn);
          }
        });
    return cell;
  }

  /**
   * Keep the Daily Puzzle badge inside the menu's visible area: shift it
   * left (or down) from its normal overhang just enough that it stays
   * {@code edge} pixels clear of the layout's edge.
   */
  private void keepBadgeOnScreen(View badge, float overX, float overY,
                                 int edge) {
    if (myLayout == null || badge.getWidth() == 0 ||
        !badge.isAttachedToWindow()) {
      return;
    }
    // The badge's untranslated position in myLayout's coordinates.
    float left = badge.getLeft();
    float top  = badge.getTop();
    android.view.ViewParent p = badge.getParent();
    while (p instanceof View && p != myLayout) {
      View pv = (View) p;
      left += pv.getLeft() + pv.getTranslationX() - pv.getScrollX();
      top  += pv.getTop()  + pv.getTranslationY() - pv.getScrollY();
      p = pv.getParent();
    }
    if (p != myLayout) {
      return;
    }
    float maxRight = myLayout.getWidth() - myLayout.getPaddingRight() - edge;
    float minTop   = myLayout.getPaddingTop() + edge;
    float tx = Math.min(overX, maxRight - (left + badge.getWidth()));
    float ty = Math.max(overY, minTop - top);
    if (tx != badge.getTranslationX()) {
      badge.setTranslationX(tx);
    }
    if (ty != badge.getTranslationY()) {
      badge.setTranslationY(ty);
    }
  }

  private void arrangeHomeGrid() {
    int[][] rows = {
      { BTN1_ID,  BTN3_ID  },   // Arcade, 2 Player
      { BTN2_ID,  BTN17_ID },   // Puzzle, Daily Puzzle
      { BTN15_ID, BTN16_ID },   // High Scores, Help & About
      { BTN4_ID,  BTN14_ID },   // Options, Exit
    };
    float dp = getResources().getDisplayMetrics().density;
    // The home screen art is 3:4, letterboxed in the middle: each button
    // takes a little under half its width.
    // Use the space the menu really has (the content view is padded by
    // system bars and cutouts, and split screen or a foldable can make
    // the window narrower than the display), falling back to the
    // display before the first layout.
    int screenW = getResources().getDisplayMetrics().widthPixels;
    int screenH = getResources().getDisplayMetrics().heightPixels;
    if (myLayout.getWidth() > 0 && myLayout.getHeight() > 0) {
      screenW = myLayout.getWidth() - myLayout.getPaddingLeft()
                - myLayout.getPaddingRight();
      screenH = myLayout.getHeight() - myLayout.getPaddingTop()
                - myLayout.getPaddingBottom();
    }
    else {
      View content = getWindow().findViewById(android.R.id.content);
      if (content != null && content.getWidth() > 0) {
        screenW = content.getWidth() - content.getPaddingLeft()
                  - content.getPaddingRight();
        screenH = content.getHeight() - content.getPaddingTop()
                  - content.getPaddingBottom();
      }
    }
    int artW    = Math.min(screenW, (screenH * 3) / 4);
    int margin  = (int) (5 * dp);
    // Two buttons and their margins, plus the grid's side padding for
    // the Daily badge's overhang (12dp each side) and a little air,
    // must fit across.
    int fitW    = (screenW - 4 * margin - (int) (2 * 16 * dp)) / 2;
    int cellW   = Math.min(Math.min((int) (artW * 0.42f), fitW),
                           (int) (200 * dp));
    LinearLayout grid = new LinearLayout(this);
    grid.setId(BTN18_ID);
    grid.setOrientation(LinearLayout.VERTICAL);
    for (int[] row : rows) {
      LinearLayout line = new LinearLayout(this);
      line.setOrientation(LinearLayout.HORIZONTAL);
      line.setGravity(Gravity.CENTER);
      for (int id : row) {
        View v = myLayout.findViewById(id);
        if (!(v instanceof Button)) {
          continue;
        }
        Button b = (Button) v;
        myLayout.removeView(b);
        b.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        b.setSingleLine(true);
        b.setWidth(cellW);
        b.setTranslationY(0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            cellW, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(margin, margin, margin, margin);
        if (id == BTN17_ID) {
          line.addView(withDailyBadge(b), lp);
        }
        else {
          line.addView(b, lp);
        }
      }
      // The Daily Puzzle's badge hangs over its button's corner.
      line.setClipChildren(false);
      line.setClipToPadding(false);
      grid.addView(line, new LinearLayout.LayoutParams(
          LinearLayout.LayoutParams.WRAP_CONTENT,
          LinearLayout.LayoutParams.WRAP_CONTENT));
    }
    grid.setClipChildren(false);
    grid.setClipToPadding(false);
    // myLayout clips each child to its own bounds, so the grid's bounds
    // must take in the Daily badge's overhang past the right column
    // (about 9dp beyond the button, 5dp of it beyond the margin).  The
    // same padding on both sides keeps the menu centred.
    int pad = (int) (12 * dp);
    grid.setPadding(pad, 0, pad, 0);
    LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                           LayoutParams.WRAP_CONTENT);
    params.addRule(RelativeLayout.CENTER_IN_PARENT);
    myLayout.addView(grid, params);
  }

  /**
   * Start a new game of a mode, or, if that mode has a saved game, ask
   * first: Continue / New Game / Back.
   * @param slot - the mode (FrozenBubble.SAVED_MODE_...).
   * @param startNew - starts a new game of the mode.
   */
  private void startOrAskToContinue(final String slot,
                                    final Runnable startNew) {
    if (!FrozenBubble.hasSavedGame(this, slot)) {
      startNew.run();
      return;
    }
    showModeMenu(FrozenBubble.savedGameTitle(this, slot),
        R.string.resume, (Runnable) () -> startSavedGame(slot),
        R.string.save_new_game, startNew);
  }

  /**
   * The Puzzle menu: Continue (when a Puzzle game is saved), New Game
   * (at the current level) and Choose Level.
   */
  private void showPuzzleMenu() {
    final String slot = FrozenBubble.SAVED_MODE_PUZZLE;
    if (FrozenBubble.hasSavedGame(this, slot)) {
      // Continue, pick a level (which starts a new game), or My Levels.
      showModeMenu(FrozenBubble.savedGameTitle(this, slot),
          R.string.resume,      (Runnable) () -> startSavedGame(slot),
          R.string.level_select_title, (Runnable) this::showLevelSelect,
          R.string.mylevels_title, (Runnable) this::startMyLevels);
    }
    else {
      // Choose Level (at the level reached), or My Levels.
      showModeMenu(getString(R.string.home_puzzle),
          R.string.level_select_title, (Runnable) this::showLevelSelect,
          R.string.mylevels_title, (Runnable) this::startMyLevels);
    }
  }

  /**
   * Puzzle › My Levels: the player's own packs and the level editor.  It
   * replaces the home screen (as a game does), which comes back after.
   */
  private void startMyLevels() {
    finished = true;
    cleanUp();
    startActivity(new Intent(this, MyLevelsActivity.class));
    finish();
  }

  private void showLevelSelect() {
    new LevelSelect(this, new LevelSelect.Host() {
      @Override
      public void click() {
        mSoundManager.playSound("stick", R.raw.stick);
      }
      @Override
      public void showPopup(AlertDialog dialog) {
        showOverDimmedMenu(dialog);
      }
      @Override
      public void play(int level) {
        FrozenBubble.selectPuzzleLevel(HomeScreen.this, level);
        startFrozenBubble(VirtualInput.PLAYER1, 1, FrozenBubble.HUMAN,
                          FrozenBubble.LOCALE_LOCAL, false, false);
      }
      @Override
      public void back() {
        // Back to the Puzzle menu.
        showPuzzleMenu();
      }
    }).show();
  }

  /**
   * A mode popup: a title, then a button per (label, action) pair, then
   * Back.
   */
  private void showModeMenu(String titleText, Object... labelsAndActions) {
    final AlertDialog dialog = new AlertDialog.Builder(HomeScreen.this).create();
    TextView title = new TextView(this);
    OptionsMenus.styleText(title, 22);
    title.setText(titleText);
    int n = labelsAndActions.length / 2;
    Button[] buttons = new Button[n + 1];
    for (int i = 0; i < n; i++) {
      final int      label  = (Integer)  labelsAndActions[2 * i];
      final Runnable action = (Runnable) labelsAndActions[(2 * i) + 1];
      buttons[i] = MenuButtons.create(this, label, v -> {
        dialog.dismiss();
        mSoundManager.playSound("stick", R.raw.stick);
        action.run();
      });
    }
    buttons[n] = MenuButtons.create(this, R.string.back, v -> {
      dialog.dismiss();
      mSoundManager.playSound("stick", R.raw.stick);
    });
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    box.addView(title);
    box.addView(MenuButtons.column(this, buttons));
    dialog.setView(box);
    showOverDimmedMenu(dialog);
  }

  /*
   * Popups over the home screen (Continue / New Game, CPU skill): like
   * the in-game menus, the menu behind is hidden and the screen dimmed,
   * so only the popup's buttons show.
   */
  private static final int MENU_DIM_COLOR = 0xA6000000; // 65% black
  private View dimOverlay = null;
  private int  openPopups = 0;
  private final java.util.List<View> hiddenForPopup =
      new java.util.ArrayList<View>();

  private void showOverDimmedMenu(AlertDialog dialog) {
    android.view.Window window = dialog.getWindow();
    if (window != null) {
      // No dialog box: the buttons float over the dimmed screen.
      window.setBackgroundDrawable(
          new android.graphics.drawable.ColorDrawable(
              android.graphics.Color.TRANSPARENT));
      // We dim the screen ourselves; don't let the window dim it twice.
      window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
    }
    openPopups++;
    setMenuDimmed(true);
    dialog.setOnDismissListener(d -> {
      openPopups = Math.max(0, openPopups - 1);
      // Another popup may have opened from this one: stay dimmed.
      if (openPopups == 0) {
        setMenuDimmed(false);
      }
    });
    dialog.show();
  }

  private void setMenuDimmed(boolean dimmed) {
    if (myLayout == null) {
      return;
    }
    if (dimmed) {
      if (!hiddenForPopup.isEmpty()) {
        return; // Already dimmed.
      }
      // Hide the menu buttons (not the background art).
      for (int i = 0; i < myLayout.getChildCount(); i++) {
        View child = myLayout.getChildAt(i);
        if ((child != myImageView) && (child != dimOverlay) &&
            (child.getVisibility() == View.VISIBLE)) {
          child.setVisibility(View.INVISIBLE);
          hiddenForPopup.add(child);
        }
      }
      if (dimOverlay == null) {
        dimOverlay = new View(this);
        dimOverlay.setBackgroundColor(MENU_DIM_COLOR);
      }
      if (dimOverlay.getParent() == null) {
        myLayout.addView(dimOverlay, new LayoutParams(
            LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
      }
    }
    else {
      for (View child : hiddenForPopup) {
        child.setVisibility(View.VISIBLE);
      }
      hiddenForPopup.clear();
      if ((dimOverlay != null) && (dimOverlay.getParent() != null)) {
        myLayout.removeView(dimOverlay);
      }
    }
  }

  /** The mode whose saved game to continue (passed to the game). */
  private String continueSlot = null;

  private void startSavedGame(String slot) {
    continueSlot = slot;
    startFrozenBubble(VirtualInput.PLAYER1, 1,
                      FrozenBubble.HUMAN,
                      FrozenBubble.LOCALE_LOCAL, false, true);
  }


  /**
   * Given that we are using a relative layout for the home screen in
   * order to display the background image and various buttons, this
   * function adds the buttons to the layout to provide multiplayer game
   * options to the player.
   * <p>The buttons are defined in relation to one another so that when
   * using keys to navigate the buttons, the appropriate button will be
   * highlighted.
   */
  private void addMultiplayerButtons() {
    /*
     * Construct the WiFi game button.
     */
    Button startWiFiGameButton = new Button(this);
    startWiFiGameButton.setOnClickListener(new Button.OnClickListener(){
      public void onClick(View v){
        buttonSelPage2 = BTN7_ID;
        mSoundManager.playSound("stick", R.raw.stick);
        /*
         * Display the player ID buttons page.
         */
        displayPage(3);
      }
    });
    startWiFiGameButton.setOnTouchListener(new Button.OnTouchListener(){
      public boolean onTouch(View v, MotionEvent event){
        if (event.getAction() == MotionEvent.ACTION_DOWN)
          v.requestFocus();
        return false;
      }
    });
    startWiFiGameButton.setText(R.string.home_wifi);
    startWiFiGameButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
    startWiFiGameButton.setWidth((int) (startWiFiGameButton.getTextSize() * 9));
    startWiFiGameButton.setTypeface(null, Typeface.BOLD);
    startWiFiGameButton.setHorizontalFadingEdgeEnabled(true);
    startWiFiGameButton.setFadingEdgeLength(5);
    MenuButtons.bubble(startWiFiGameButton);
    startWiFiGameButton.setId(BTN7_ID);
    startWiFiGameButton.setFocusable(true);
    startWiFiGameButton.setFocusableInTouchMode(true);
    LayoutParams myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                             LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.topMargin = 15;
    myParams.bottomMargin = 15;
    /*
     * Add view to layout.
     */
    myLayout.addView(startWiFiGameButton, myParams);
    /*
     * Construct the Bluetooth network game button.
     */
    Button startBluetoothGameButton = new Button(this);
    startBluetoothGameButton.setOnClickListener(new Button.OnClickListener(){
      public void onClick(View v){
        buttonSelPage2 = BTN6_ID;
        mSoundManager.playSound("stick", R.raw.stick);
        requestBluetoothThenShowDevices();
      }
    });
    startBluetoothGameButton.setOnTouchListener(new Button.OnTouchListener(){
      public boolean onTouch(View v, MotionEvent event){
        if (event.getAction() == MotionEvent.ACTION_DOWN)
          v.requestFocus();
        return false;
      }
    });
    startBluetoothGameButton.setText(R.string.home_bluetooth);
    startBluetoothGameButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
    startBluetoothGameButton.setWidth((int) (startBluetoothGameButton.getTextSize() * 9));
    startBluetoothGameButton.setTypeface(null, Typeface.BOLD);
    startBluetoothGameButton.setHorizontalFadingEdgeEnabled(true);
    startBluetoothGameButton.setFadingEdgeLength(5);
    MenuButtons.bubble(startBluetoothGameButton);
    startBluetoothGameButton.setId(BTN6_ID);
    startBluetoothGameButton.setFocusable(true);
    startBluetoothGameButton.setFocusableInTouchMode(true);
    /*
     * Only disable Bluetooth play on phones with no Bluetooth.  (The
     * paired device list can't be read until the permission is granted
     * on Android 12+, and the permission is requested from this button,
     * so checking the list here disabled the button for good.)
     */
    if (BluetoothManager.adapter(this) == null) {
      startBluetoothGameButton.setEnabled(false);
    }
    myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.addRule(RelativeLayout.ABOVE, startWiFiGameButton.getId());
    myParams.topMargin = 15;
    myParams.bottomMargin = 15;
    /*
     * Add view to layout.
     */
    myLayout.addView(startBluetoothGameButton, myParams);
    /*
     * Construct the Player vs. CPU game button.
     */
    Button startCPUGameButton = new Button(this);
    startCPUGameButton.setOnClickListener(new Button.OnClickListener(){
      public void onClick(View v){
        buttonSelPage2 = BTN5_ID;
        mSoundManager.playSound("stick", R.raw.stick);
        /*
         * Ask for the CPU skill, then start the 2 player game.
         */
        showCpuSkillMenu();
      }
    });
    startCPUGameButton.setOnTouchListener(new Button.OnTouchListener(){
      public boolean onTouch(View v, MotionEvent event){
        if (event.getAction() == MotionEvent.ACTION_DOWN)
          v.requestFocus();
        return false;
      }
    });
    startCPUGameButton.setText(R.string.home_vs_cpu);
    startCPUGameButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
    startCPUGameButton.setWidth((int) (startCPUGameButton.getTextSize() * 9));
    startCPUGameButton.setTypeface(null, Typeface.BOLD);
    startCPUGameButton.setHorizontalFadingEdgeEnabled(true);
    startCPUGameButton.setFadingEdgeLength(5);
    MenuButtons.bubble(startCPUGameButton);
    startCPUGameButton.setId(BTN5_ID);
    startCPUGameButton.setFocusable(true);
    startCPUGameButton.setFocusableInTouchMode(true);
    myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.addRule(RelativeLayout.ABOVE, startBluetoothGameButton.getId());
    myParams.topMargin = 15;
    myParams.bottomMargin = 15;
    /*
     * Add view to layout.
     */
    myLayout.addView(startCPUGameButton, myParams);
    /*
     * Construct the local 2 player game button.
     */
    Button startLocal2PlayerGameButton = new Button(this);
    startLocal2PlayerGameButton.setOnClickListener(new Button.OnClickListener(){
      public void onClick(View v){
        int numGamepads = numGamepadsConnected();
        buttonSelPage2 = BTN8_ID;
        mSoundManager.playSound("stick", R.raw.stick);
        /*
         * Only start a local 2 player game if at least one gamepad is
         * connected.
         */
        if (numGamepads > 0) {
          /*
           * Process the button tap and start a 2 player game.
           */
          startFrozenBubble(VirtualInput.PLAYER1, 2,
                            FrozenBubble.HUMAN,
                            FrozenBubble.LOCALE_LOCAL, false, false);
        }
        else {
          numGamepadsDialog(numGamepads);
        }
      }
    });
    startLocal2PlayerGameButton.setOnTouchListener(new Button.OnTouchListener(){
      public boolean onTouch(View v, MotionEvent event){
        if (event.getAction() == MotionEvent.ACTION_DOWN)
          v.requestFocus();
        return false;
      }
    });
    startLocal2PlayerGameButton.setText(R.string.home_local);
    startLocal2PlayerGameButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
    startLocal2PlayerGameButton.setWidth((int) (startLocal2PlayerGameButton.getTextSize() * 9));
    startLocal2PlayerGameButton.setTypeface(null, Typeface.BOLD);
    startLocal2PlayerGameButton.setHorizontalFadingEdgeEnabled(true);
    startLocal2PlayerGameButton.setFadingEdgeLength(5);
    MenuButtons.bubble(startLocal2PlayerGameButton);
    startLocal2PlayerGameButton.setId(BTN8_ID);
    startLocal2PlayerGameButton.setFocusable(true);
    startLocal2PlayerGameButton.setFocusableInTouchMode(true);
    myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.addRule(RelativeLayout.BELOW, startWiFiGameButton.getId());
    myParams.topMargin = 15;
    myParams.bottomMargin = 15;
    /*
     * Add view to layout.
     */
    myLayout.addView(startLocal2PlayerGameButton, myParams);
    addExitOrBackButton(startLocal2PlayerGameButton.getId());
  }

  /**
   * Given that we are using a relative layout for the home screen in
   * order to display the background image and various buttons, this
   * function adds the buttons to the layout to provide player ID
   * selection options to the player.
   * <p>The buttons are defined in relation to one another so that when
   * using keys to navigate the buttons, the appropriate button will be
   * highlighted.
   */
  private void addPlayerSelectButtons() {
    /*
     * Construct the player 2 button.
     */
    Button player2Button = new Button(this);
    player2Button.setOnClickListener(new Button.OnClickListener(){
      public void onClick(View v){
        buttonSelPage3 = BTN10_ID;
        mSoundManager.playSound("stick", R.raw.stick);
        /*
         * Process the button tap and start a 2 player game.
         */
        if (buttonSelPage2 == BTN6_ID) {
          startFrozenBubble(VirtualInput.PLAYER2, 2,
                            FrozenBubble.HUMAN,
                            FrozenBubble.LOCALE_BLUETOOTH, false, false);
        }
        else if (buttonSelPage2 == BTN7_ID) {
          startFrozenBubble(VirtualInput.PLAYER2, 2,
                            FrozenBubble.HUMAN,
                            FrozenBubble.LOCALE_WIFI, false, false);
        }
      }
    });
    player2Button.setOnTouchListener(new Button.OnTouchListener(){
      public boolean onTouch(View v, MotionEvent event){
        if (event.getAction() == MotionEvent.ACTION_DOWN)
          v.requestFocus();
        return false;
      }
    });
    player2Button.setText(R.string.home_player2);
    player2Button.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
    player2Button.setWidth((int) (player2Button.getTextSize() * 9));
    player2Button.setTypeface(null, Typeface.BOLD);
    player2Button.setHorizontalFadingEdgeEnabled(true);
    player2Button.setFadingEdgeLength(5);
    MenuButtons.bubble(player2Button);
    player2Button.setId(BTN10_ID);
    player2Button.setFocusable(true);
    player2Button.setFocusableInTouchMode(true);
    LayoutParams myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                             LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.topMargin = 15;
    myParams.bottomMargin = 15;
    /*
     * Add view to layout.
     */
    myLayout.addView(player2Button, myParams);
    /*
     * Construct the player 1 button.
     */
    Button player1Button = new Button(this);
    player1Button.setOnClickListener(new Button.OnClickListener(){
      public void onClick(View v){
        buttonSelPage3 = BTN9_ID;
        mSoundManager.playSound("stick", R.raw.stick);
        /*
         * Process the button tap and start a 2 player game.
         */
        if (buttonSelPage2 == BTN6_ID) {
          startFrozenBubble(VirtualInput.PLAYER1, 2,
                            FrozenBubble.HUMAN,
                            FrozenBubble.LOCALE_BLUETOOTH, false, false);
        }
        else if (buttonSelPage2 == BTN7_ID) {
          startFrozenBubble(VirtualInput.PLAYER1, 2,
                            FrozenBubble.HUMAN,
                            FrozenBubble.LOCALE_WIFI, false, false);
        }
      }
    });
    player1Button.setOnTouchListener(new Button.OnTouchListener(){
      public boolean onTouch(View v, MotionEvent event){
        if (event.getAction() == MotionEvent.ACTION_DOWN)
          v.requestFocus();
        return false;
      }
    });
    player1Button.setText(R.string.home_player1);
    player1Button.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
    player1Button.setWidth((int) (player1Button.getTextSize() * 9));
    player1Button.setTypeface(null, Typeface.BOLD);
    player1Button.setHorizontalFadingEdgeEnabled(true);
    player1Button.setFadingEdgeLength(5);
    MenuButtons.bubble(player1Button);
    player1Button.setId(BTN9_ID);
    player1Button.setFocusable(true);
    player1Button.setFocusableInTouchMode(true);
    myParams = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                LayoutParams.WRAP_CONTENT);
    myParams.addRule(RelativeLayout.CENTER_IN_PARENT);
    myParams.addRule(RelativeLayout.ABOVE, player2Button.getId());
    myParams.topMargin = 15;
    myParams.bottomMargin = 15;
    /*
     * Add view to layout.
     */
    myLayout.addView(player1Button, myParams);
    addExitOrBackButton(player2Button.getId());
  }

  private void backKeyPress() {
    /*
     * If the multiplayer player select page is active, go back to the
     * multiplayer game page.
     * 
     * If any other page is displayed other than the home page, go back
     * to the home page.
     *
     * Otherwise if the home page is currently displayed, exit the home
     * screen activity.
     */
    if (pageSelected == 3) {
      displayPage(2);
    }
    else if (pageSelected > 1) {
      displayPage(1);
    }
    else {
      finished = true;
      cleanUp();
      finish();
    }
  }

  /*
   * Demo mode (see DemoMode): after a while with nothing touched on the
   * main menu, the CPU plays Arcade, dimmed, behind the buttons.  Any
   * touch, key or controller input stops it; the tap that stops it does
   * nothing else.
   */
  private final android.os.Handler demoHandler =
      new android.os.Handler(android.os.Looper.getMainLooper());
  private final Runnable demoStarter = this::startDemo;
  private GameView demoView    = null;
  private View     demoDim     = null;
  private TextView demoLabel   = null;
  private boolean  resumed     = false;
  /** The touch or key that stopped the demo: ignored until released. */
  private boolean  demoSwallow = false;

  /** Start (again) counting the idle time before the demo. */
  private void scheduleDemo() {
    demoHandler.removeCallbacks(demoStarter);
    if (homeShown && !finished && (demoView == null)) {
      demoHandler.postDelayed(demoStarter, DemoMode.IDLE_MS);
    }
  }

  private void startDemo() {
    if ((demoView != null) || finished || !homeShown || !resumed ||
        (myLayout == null)) {
      return;
    }
    if ((pageSelected != 1) || (openPopups > 0) || !hasWindowFocus() ||
        !DemoMode.allowed(this)) {
      // Not now (another page, a popup, Battery Saver, switched off).
      scheduleDemo();
      return;
    }
    DemoMode.begin();
    try {
      demoView = new GameView(this, true);
    } catch (RuntimeException e) {
      demoView = null;
      DemoMode.end();
      return;
    }
    // Under everything: the game, then the dark layer, then the buttons.
    myLayout.addView(demoView, 0, new LayoutParams(
        LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    demoDim = new View(this);
    demoDim.setBackgroundColor(DemoMode.DIM_COLOR);
    myLayout.addView(demoDim, 1, new LayoutParams(
        LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    demoLabel = new TextView(this);
    demoLabel.setText(R.string.demo_label);
    demoLabel.setTextColor(0xB4FFFFFF);
    demoLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
    demoLabel.setTypeface(Typeface.DEFAULT_BOLD);
    demoLabel.setShadowLayer(4f, 0f, 0f, 0xFF000000);
    LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT,
                                       LayoutParams.WRAP_CONTENT);
    lp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
    lp.addRule(RelativeLayout.CENTER_HORIZONTAL);
    lp.topMargin = (int) (24 * getResources().getDisplayMetrics().density);
    myLayout.addView(demoLabel, 2, lp);
    // The game shows through where the menu's picture was.
    myImageView.setVisibility(View.INVISIBLE);
    demoView.startDemo();
  }

  private void stopDemo() {
    demoHandler.removeCallbacks(demoStarter);
    if (demoView == null) {
      return;
    }
    GameView view = demoView;
    demoView = null;
    view.cleanUp();
    if (myLayout != null) {
      myLayout.removeView(view);
      myLayout.removeView(demoDim);
      myLayout.removeView(demoLabel);
    }
    demoDim   = null;
    demoLabel = null;
    if (myImageView != null) {
      myImageView.setVisibility(View.VISIBLE);
    }
    DemoMode.end();
  }

  /** Any input: stop the demo (the input does nothing else). */
  private boolean demoInput(boolean down) {
    if (down) {
      demoSwallow = (demoView != null);
      stopDemo();
      scheduleDemo();
    }
    return demoSwallow;
  }

  @Override
  public boolean dispatchTouchEvent(MotionEvent event) {
    int action = event.getActionMasked();
    if (demoInput(action == MotionEvent.ACTION_DOWN)) {
      if ((action == MotionEvent.ACTION_UP) ||
          (action == MotionEvent.ACTION_CANCEL)) {
        demoSwallow = false;
      }
      return true;
    }
    return super.dispatchTouchEvent(event);
  }

  @Override
  public boolean dispatchKeyEvent(KeyEvent event) {
    boolean down = (event.getAction() == KeyEvent.ACTION_DOWN) &&
                   (event.getRepeatCount() == 0);
    if (demoInput(down)) {
      if (event.getAction() == KeyEvent.ACTION_UP) {
        demoSwallow = false;
      }
      return true;
    }
    return super.dispatchKeyEvent(event);
  }

  @Override
  public boolean dispatchGenericMotionEvent(MotionEvent event) {
    // A controller's stick: stops the demo, then moves through the menu.
    if (demoInput(true)) {
      demoSwallow = false;
      return true;
    }
    return super.dispatchGenericMotionEvent(event);
  }

  /** The language this screen was created in (see LocaleHelper). */
  private String shownLanguage = "";

  private void reloadForLanguage() {
    finished = true;
    cleanUp();
    Intent intent = new Intent(this, HomeScreen.class);
    intent.putExtra("startHomeScreen", true);
    intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
    startActivity(intent);
    finish();
    noTransition();
  }

  /** No animation between the screens (the home screen reloading). */
  @SuppressWarnings("deprecation")
  private void noTransition() {
    if (android.os.Build.VERSION.SDK_INT >= 34) {
      overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0);
      overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0);
    }
    else {
      overridePendingTransition(0, 0);  // Deprecated from Android 14.
    }
  }

  private void cleanUp() {
    stopDemo();
    if (mSoundManager != null) {
      mSoundManager.cleanUp();
    }
    mSoundManager = null;
    if (myModPlayer != null) {
      myModPlayer.destroyMusicPlayer();
    }
    myModPlayer = null;
    unwatchMenuMusic();
  }

  /** Screens that share the home screen's music. */
  private boolean isMenuScreen(Activity a) {
    return (a == this) || (a instanceof HelpActivity) ||
           (a instanceof PreferencesActivity);
  }

  /**
   * Keep the menu music going across the home screen, Help & About and
   * Options.  Each is its own activity, and pausing in onPause stopped
   * the music (and gave up audio focus) every time one opened.
   */
  private void watchMenuMusic() {
    if (menuMusicWatch != null) {
      return;
    }
    menuScreensStarted = 0;
    menuMusicWatch = new android.app.Application.ActivityLifecycleCallbacks() {
      @Override
      public void onActivityStarted(Activity a) {
        if (isMenuScreen(a)) {
          menuScreensStarted++;
        }
      }
      @Override
      public void onActivityResumed(Activity a) {
        if (myModPlayer == null) {
          return;
        }
        if (a instanceof ScrollingCredits) {
          myModPlayer.pausePlay();         // Credits plays its own song.
        }
        else if ((a != HomeScreen.this) && isMenuScreen(a)) {
          // Back from Credits, or back to the app on Help or Options.
          myModPlayer.setMusicOn(Prefs.get(a)
              .getBoolean(OptionsMenus.KEY_MUSIC, true));
          myModPlayer.unPausePlay();
        }
      }
      @Override
      public void onActivityStopped(Activity a) {
        if (isMenuScreen(a)) {
          menuScreensStarted = Math.max(0, menuScreensStarted - 1);
          if ((menuScreensStarted == 0) && (myModPlayer != null)) {
            myModPlayer.pausePlay();         // the app left the screen
          }
        }
      }
      @Override public void onActivityCreated(Activity a, Bundle b) {}
      @Override public void onActivityPaused(Activity a) {}
      @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
      @Override public void onActivityDestroyed(Activity a) {}
    };
    getApplication().registerActivityLifecycleCallbacks(menuMusicWatch);
    /*
     * Music turned on or off in Options takes effect at once, now that
     * the music keeps playing behind the Options screen.
     */
    musicPrefWatch = (sp, key) -> {
      if (OptionsMenus.KEY_MUSIC.equals(key) && (myModPlayer != null)) {
        boolean on = sp.getBoolean(key, true);
        myModPlayer.setMusicOn(on);
        if (on) {
          myModPlayer.unPausePlay();
        }
      }
    };
    Prefs.get(this).registerOnSharedPreferenceChangeListener(musicPrefWatch);
  }

  private void unwatchMenuMusic() {
    if (menuMusicWatch != null) {
      getApplication().unregisterActivityLifecycleCallbacks(menuMusicWatch);
      menuMusicWatch = null;
    }
    if (musicPrefWatch != null) {
      Prefs.get(this).unregisterOnSharedPreferenceChangeListener(musicPrefWatch);
      musicPrefWatch = null;
    }
  }

  /**
   * Easy / Normal / Hard / Expert / Cancel, as bubble-style menu buttons, shown
   * when Player vs. CPU is chosen.  The choice is remembered and used by
   * the CPU (including when a saved game is continued).
   */
  /**
   * New Arcade game: choose the difficulty first.  The last one chosen
   * (Normal at first) is marked; it is the same setting as Options >
   * Gameplay > Difficulty.
   */
  private void showArcadeDifficultyMenu() {
    final AlertDialog dialog = new AlertDialog.Builder(HomeScreen.this).create();
    final SharedPreferences sp = Prefs.get(this);
    int current = sp.getInt(OptionsMenus.KEY_DIFFICULTY,
                            org.jfedor.frozenbubble.LevelManager.NORMAL);
    int first = org.jfedor.frozenbubble.LevelManager.EASY;
    int last  = org.jfedor.frozenbubble.LevelManager.LUDICROUS;
    Button[] buttons = new Button[(last - first) + 2];
    for (int d = first; d <= last; d++) {
      final int difficulty = d;
      String name = OptionsMenus.difficultyName(this, d);
      if (d == current) {
        name = "● " + name;
      }
      buttons[d - first] = MenuButtons.create(this, name, v -> {
        dialog.dismiss();
        mSoundManager.playSound("stick", R.raw.stick);
        sp.edit().putInt(OptionsMenus.KEY_DIFFICULTY, difficulty).apply();
        restoreGamePrefs();
        startFrozenBubble(VirtualInput.PLAYER1, 1, FrozenBubble.HUMAN,
                          FrozenBubble.LOCALE_LOCAL, true, false);
      });
    }
    buttons[buttons.length - 1] = MenuButtons.create(this, R.string.back, v -> {
      dialog.dismiss();
      mSoundManager.playSound("stick", R.raw.stick);
    });
    TextView title = new TextView(this);
    OptionsMenus.styleText(title, 22);
    title.setText(R.string.opt_difficulty);
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    box.addView(title);
    box.addView(MenuButtons.column(this, buttons));
    android.widget.ScrollView scroll = new android.widget.ScrollView(this);
    scroll.addView(box);
    dialog.setView(scroll);
    showOverDimmedMenu(dialog);
  }

  private void showCpuSkillMenu() {
    final AlertDialog dialog = new AlertDialog.Builder(HomeScreen.this).create();
    final int[] labels = { R.string.cpu_easy, R.string.cpu_normal,
                           R.string.cpu_hard, R.string.cpu_expert };
    final int[] skills = { org.gsanson.frozenbubble.Freile.SKILL_EASY,
                           org.gsanson.frozenbubble.Freile.SKILL_NORMAL,
                           org.gsanson.frozenbubble.Freile.SKILL_HARD,
                           org.gsanson.frozenbubble.Freile.SKILL_EXPERT };
    Button[] buttons = new Button[labels.length + 1];
    for (int i = 0; i < labels.length; i++) {
      final int skill = skills[i];
      buttons[i] = MenuButtons.create(this, labels[i], v -> {
        dialog.dismiss();
        mSoundManager.playSound("stick", R.raw.stick);
        ComputerAI.setSkill(HomeScreen.this, skill);
        startFrozenBubble(VirtualInput.PLAYER1, 2,
                          FrozenBubble.CPU,
                          FrozenBubble.LOCALE_LOCAL, false, false);
      });
    }
    buttons[labels.length] = MenuButtons.create(this, R.string.cancel,
                                                v -> dialog.dismiss());
    dialog.setView(MenuButtons.column(this, buttons));
    showOverDimmedMenu(dialog);
  }

  private static final int REQUEST_BLUETOOTH_CONNECT = 1001;
  private static final int REQUEST_ENABLE_BLUETOOTH  = 1002;

  /**
   * Android 12+ requires the BLUETOOTH_CONNECT runtime permission before
   * paired devices can be listed or sockets opened.
   */
  private void requestBluetoothThenShowDevices() {
    if ((android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) &&
        (checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) !=
         android.content.pm.PackageManager.PERMISSION_GRANTED)) {
      requestPermissions(
          new String[] { android.Manifest.permission.BLUETOOTH_CONNECT },
          REQUEST_BLUETOOTH_CONNECT);
      return;
    }
    enableBluetoothThenShowDevices();
  }

  /**
   * If Bluetooth is switched off, ask the player to turn it on (apps
   * can no longer switch it on themselves), then list paired devices.
   */
  private void enableBluetoothThenShowDevices() {
    android.bluetooth.BluetoothAdapter adapter = BluetoothManager.adapter(this);
    boolean enabled;
    try {
      enabled = (adapter != null) && adapter.isEnabled();
    } catch (SecurityException se) {
      enabled = false;
    }
    if ((adapter != null) && !enabled) {
      try {
        startActivityForResult(
            new Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE),
            REQUEST_ENABLE_BLUETOOTH);
        return;
      } catch (RuntimeException e) {
        // No system prompt available: fall through to the device list.
      }
    }
    displayBluetoothDevicesList();
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode,
                                  Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    if ((requestCode == REQUEST_ENABLE_BLUETOOTH) && (resultCode == RESULT_OK)) {
      displayBluetoothDevicesList();
    }
  }

  /**
   * Explain that the other phone must be paired first, with a shortcut
   * to Android's Bluetooth settings.
   */
  private void showNoPairedDevices() {
    new AlertDialog.Builder(HomeScreen.this)
    .setIcon(R.drawable.bluetooth)
    .setTitle(R.string.menu_bluetooth_device)
    .setMessage(R.string.bt_no_paired)
    .setPositiveButton(R.string.bt_settings,
                       new DialogInterface.OnClickListener() {
      @Override
      public void onClick(DialogInterface dialog, int which) {
        try {
          startActivity(new Intent(
              android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));
        } catch (RuntimeException e) {
          // No settings screen available.
        }
      }
    })
    .setNegativeButton(R.string.cancel, null)
    .show();
  }

  @Override
  public void onRequestPermissionsResult(int requestCode,
                                         String[] permissions,
                                         int[] grantResults) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    if (requestCode == REQUEST_BLUETOOTH_CONNECT) {
      if ((grantResults.length > 0) &&
          (grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED)) {
        enableBluetoothThenShowDevices();
      }
      else {
        android.widget.Toast.makeText(this,
            R.string.bt_permission_needed,
            android.widget.Toast.LENGTH_LONG).show();
      }
    }
  }

  private void displayBluetoothDevicesList() {
    AlertDialog.Builder builderSingle =
        new AlertDialog.Builder(HomeScreen.this);
    builderSingle.setIcon(R.drawable.bluetooth);
    builderSingle.setTitle(R.string.menu_bluetooth_device);

    final ArrayAdapter<String> arrayAdapter =
        new ArrayAdapter<String>(HomeScreen.this,
                                 android.R.layout.select_dialog_singlechoice);

    BluetoothDevice[] devices = BluetoothManager.getPairedDevices(this);
    if ((devices == null) || (devices.length == 0)) {
      showNoPairedDevices();
      return;
    }
    for (int index = 0; index < devices.length; index++) {
      String name;
      try {
        name = devices[index].getName();
      } catch (SecurityException se) {
        name = null;
      }
      arrayAdapter.add((name != null) ? name : devices[index].getAddress());
    }

    builderSingle.setNegativeButton(R.string.cancel,
                                    new DialogInterface.OnClickListener() {
      @Override
      public void onClick(DialogInterface dialog, int which) {
        dialog.dismiss();
      }
    });

    builderSingle.setAdapter(arrayAdapter,
                             new DialogInterface.OnClickListener() {
      @Override
      public void onClick(DialogInterface dialog, int which) {
        SharedPreferences sp =
            Prefs.get(HomeScreen.this);
        myPreferences.bluetooth = which;
        PreferencesActivity.saveDefaultPreferences(myPreferences, sp);
        /*
         * Display the player ID buttons page.
         */
        displayPage(3);
      }
    });

    builderSingle.show();
  }

  /**
   * Manage a set of button "pages", where each page displays buttons.
   * The pages are indexed by a unique identifier.  When a valid page
   * identifier is provided, all buttons corresponding to other pages
   * are removed and the buttons for the requested page ID are added.
   * @param pageID - the requested page identifier (1-based).
   */
  private void displayPage(int pageID) {
    pageSelected = pageID;
    scheduleDemo();
    removeDynamicViews();
    switch (pageID) {
      default:
      case 1:
        addHomeButtons();
        selectInitialButton(buttonSelPage1);
        break;
      case 2:
        addMultiplayerButtons();
        selectInitialButton(buttonSelPage2);
        break;
      case 3:
        addPlayerSelectButtons();
        selectInitialButton(buttonSelPage3);
        break;
      case 4:
        addGameExtrasButtons();
        selectInitialButton(buttonSelPage4);
        break;
    }
  }

  private void numGamepadsDialog(int numGamepads) {
    AlertDialog.Builder builder = new AlertDialog.Builder(HomeScreen.this);
    /*
     * Set the dialog title.
     */
    builder.setTitle(R.string.input_not_found);
    /*
     * Set the dialog message.
     */
    builder.setMessage(getResources().getQuantityString(
        R.plurals.gamepads_found, numGamepads, numGamepads))
    /*
     * Set the action buttons.
     */
    .setPositiveButton(R.string.ok, new DialogInterface.OnClickListener() {
      @Override
      public void onClick(DialogInterface dialog, int id) {
        // User clicked OK.  Do nothing - the dialog will be closed.
      }
    });
    builder.create();
    builder.show();
  }

  /**
   * NOTE: The InputDevice SOURCE_GAMEPAD input type was added in API
   * 12.  It is a derivative of the input source class
   * SOURCE_CLASS_BUTTON.
   * @return the total number of gamepad input devices.
   */
  private int numGamepadsConnected() {
    int[] deviceIds   = InputDevice.getDeviceIds();
    int   numGamepads = 0;

    for (int id : deviceIds) {
      InputDevice device = InputDevice.getDevice(id);
      if (((device.getSources() & InputDevice.SOURCE_GAMEPAD) ==
          InputDevice.SOURCE_GAMEPAD) ||
          ((device.getSources() & InputDevice.SOURCE_JOYSTICK) ==
          InputDevice.SOURCE_JOYSTICK)) {
        numGamepads++;
      }
    }

    return numGamepads;
  }

  private void removeDynamicViews() {
    removeViewByID(BTN1_ID);
    removeViewByID(BTN2_ID);
    removeViewByID(BTN3_ID);
    removeViewByID(BTN4_ID);
    removeViewByID(BTN5_ID);
    removeViewByID(BTN6_ID);
    removeViewByID(BTN7_ID);
    removeViewByID(BTN8_ID);
    removeViewByID(BTN9_ID);
    removeViewByID(BTN10_ID);
    removeViewByID(BTN11_ID);
    removeViewByID(BTN12_ID);
    removeViewByID(BTN13_ID);
    removeViewByID(BTN14_ID);
    removeViewByID(BTN15_ID);
    removeViewByID(BTN16_ID);
    removeViewByID(BTN17_ID);
    removeViewByID(BTN18_ID);
  }

  @Override
  public boolean onKeyDown(int keyCode, KeyEvent event) {
    if (BackKey.isLegacy(keyCode)) {
      backKeyPress();
      return true;
    }
    return super.onKeyDown(keyCode, event);
  }

  /*
   * (non-Javadoc)
   * @see android.app.Activity#onCreate(android.os.Bundle)
   * Called when the activity is first created.
   */
  @Override
  protected void attachBaseContext(android.content.Context base) {
    // Show the language chosen in Options (or the phone's).
    super.attachBaseContext(com.efortin.frozenbubble.LocaleHelper.wrap(base));
  }

  @Override
  public void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    BackKey.handle(this, this::backKeyPress);
    watchMenuMusic();
    Stats.init(this);
    shownLanguage = LocaleHelper.getLanguage(this);
    finished = false;
    restoreGamePrefs();
    /*
     * Remove the title bar and configure the window layout.
     */
    requestWindowFeature(Window.FEATURE_NO_TITLE);
    myLayout = new RelativeLayout(this);
    myLayout.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT,
                                              LayoutParams.MATCH_PARENT));
    myImageView = new BackdropImageView(this);

    /*
     * Restore the player saved and system save flags.
     */
    FrozenBubble.migrateSavedGame(this);
    SharedPreferences mConfig =
        Prefs.get(this);
    playerSave         = FrozenBubble.hasAnySavedGame(this);
    boolean systemSave = mConfig.getBoolean("systemSave", false );

    if (FrozenBubble.numPlayers != 0)
      startFrozenBubble();
    else if (getIntent().hasExtra("startHomeScreen")) {
      setBackgroundImage(GameView.chooseArt(this, R.drawable.home_screen_hd, R.drawable.home_screen));
      setContentView(myLayout);
      setWindowLayout();
      startHomeScreen();
    }
    else {
      /*
       * A game left mid-play is now saved automatically and offered as
       * Continue on the menu, so a fresh launch always shows the splash
       * and menu instead of jumping into a (new) game.
       */
      if (systemSave) {
        Editor editor = mConfig.edit();
        editor.putBoolean("systemSave", false);
        editor.commit();
      }
      {
        setBackgroundImage(GameView.chooseArt(this, R.drawable.splash_hd, R.drawable.splash));
        setContentView(myLayout);
        setWindowLayout();
        /*
         * Thread for managing the splash screen.
         */
        splashThread = new Thread() {
          @Override
          public void run() {
            try {
              synchronized(this) {
                /*
                 * Display the splash screen image for 3 seconds.
                 */
                wait(3000);
              }
            } catch (InterruptedException e) {
            } finally {
              if (!finished) {
                runOnUiThread(new Runnable() {
                  public void run() {
                    startHomeScreen();
                  }
                });
              }
            }
          }
        };
        splashThread.start();
      }
    }
  }

  @Override
  public void onPause() {
    super.onPause();
    resumed = false;
    stopDemo();
    // The music pauses in onActivityStopped (see watchMenuMusic), not
    // here, so it keeps playing when Help & About or Options opens.
  }

  @Override
  protected void onDestroy() {
    unwatchMenuMusic();
    super.onDestroy();
  }

  @Override
  public void onResume() {
    super.onResume();
    resumed = true;
    scheduleDemo();
    if (!LocaleHelper.getLanguage(this).equals(shownLanguage)) {
      // The language was changed in Options: reload the menu in it.
      reloadForLanguage();
      return;
    }
    if (myModPlayer != null) {
      restoreGamePrefs();
      // Apply a change made in Options, then resume (if music is on).
      myModPlayer.setMusicOn(myPreferences.musicOn);
      myModPlayer.unPausePlay();
    }
  }

  /*
   * (non-Javadoc)
   * @see android.app.Activity#onTouchEvent(android.view.MotionEvent)
   * Invoked when the screen is touched.
   */
  @Override
  public boolean onTouchEvent(MotionEvent event) {
    if (event.getAction() == MotionEvent.ACTION_DOWN) {
      if (splashThread != null) {
        synchronized(splashThread) {
          splashThread.notifyAll();
        }
      }
    }
    return true;
  }

  @Override
  public void onWindowFocusChanged (boolean hasFocus) {
    super.onWindowFocusChanged(hasFocus);
    if (hasFocus) {
      restoreGamePrefs();
      setWindowLayout ();
      scheduleDemo();
    }
    else {
      // e.g. the notification shade or a popup.
      stopDemo();
    }
  }

  private void removeViewByID(int id) {
    if (myLayout != null) {
      myLayout.removeView(myLayout.findViewById(id));
    }
  }

  private void restoreGamePrefs() {
    SharedPreferences sp =
        Prefs.get(this);
    myPreferences = PreferencesActivity.getDefaultPrefs(sp);
    /*
     * Also apply them app-wide right away.  Sound effects check the
     * app-wide settings, which otherwise keep their defaults (sound on)
     * until a game or the Options screen loads them, so the first
     * button tap after launch played a sound even with sound off (#61).
     */
    FrozenBubble.setPrefs(myPreferences);
  }

  private void selectInitialButton(int initialButton) {
    /*
     * On a touch screen every menu button looks the same: buttons don't
     * take focus from a tap (a focused button is drawn in a different
     * colour), and there is no initial highlight.  With a keyboard,
     * controller or remote, Android leaves touch mode and the focused
     * button is highlighted as usual.
     */
    for (int i = 0; i < myLayout.getChildCount(); i++) {
      View child = myLayout.getChildAt(i);
      if (child instanceof Button) {
        child.setFocusableInTouchMode(false);
      }
      else if ((child instanceof LinearLayout) && (child.getId() == BTN18_ID)) {
        // The main menu's grid: its rows of buttons.
        LinearLayout grid = (LinearLayout) child;
        for (int r = 0; r < grid.getChildCount(); r++) {
          View line = grid.getChildAt(r);
          if (line instanceof LinearLayout) {
            LinearLayout l = (LinearLayout) line;
            for (int c = 0; c < l.getChildCount(); c++) {
              View cell = l.getChildAt(c);
              if (cell instanceof FrameLayout) {
                // The Daily Puzzle: its button, under its badge.
                cell = ((FrameLayout) cell).getChildAt(0);
              }
              cell.setFocusableInTouchMode(false);
            }
          }
        }
      }
    }
    if (myLayout.isInTouchMode()) {
      return;
    }
    /*
     * Select the last button that was pressed.
     */
    Button selectedButton = (Button) myLayout.findViewById(initialButton);
    if (selectedButton == null) {
      /*
       * The remembered button isn't on this page now (e.g. Continue
       * after the saved game is gone): use the page's first button.
       */
      selectedButton = (Button) myLayout.findViewById(BTN1_ID);
      if (selectedButton == null) {
        return;
      }
    }
    selectedButton.requestFocus();
    selectedButton.setSelected(true);
  }

  private void setBackgroundImage(int resId) {
    if (myImageView.getParent() != null)
      myLayout.removeView(myImageView);

    myImageView.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT,
                                                 LayoutParams.MATCH_PARENT));
    myImageView.setImageResource(resId);
    myImageView.setId(SCREEN_ID);
    myLayout.addView(myImageView);
  }

  /**
   * Set the window layout according to the game preferences.
   * <p>Requesting that the title bar be removed <b>must</b> be
   * performed before setting the view content by applying the XML
   * layout, or it will generate an exception.
   */
  private void setWindowLayout() {
    // Full screen (or not) as chosen in Options.
    SystemUi.apply(this, myPreferences.fullscreen);

    if (myLayout != null) {
      myLayout.requestLayout();
    }
  }

  /**
   * Start the game with the specified number of players in the
   * specified locale.  A 1 player game can only be played locally.
   * @param myPlayerId - the local player ID.
   * @param numPlayers - the number of players (1 or 2).
   * @param opponentId - the opponent type ID, human or CPU.
   * @param gameLocale - the location of the opponent.  A local opponent
   * will be played by the CPU.  A LAN opponent will be played over the
   * network using multicasting, and an internet opponent will be played
   * using TCP.
   * @param arcadeGame - endless arcade game that scrolls new bubbles.
   * @param playerSave - load saved game information.
   */
  private void startFrozenBubble(int     myPlayerId,
                                 int     numPlayers,
                                 int     opponentId,
                                 int     gameLocale,
                                 boolean arcadeGame,
                                 boolean playerSave) {
    finished = true;
    /*
     * Coming back from the game shows the main menu, where Continue /
     * New Game is offered (it used to reopen the 2 Player page after a
     * 2 player game).  The mode's button is preselected.
     */
    pageSelected   = 1;
    buttonSelPage1 = (numPlayers > 1) ? BTN3_ID :
                     (arcadeGame ? BTN1_ID : BTN2_ID);
    /*
     * Since the default game activity creates its own player,
     * destroy the current player.
     */
    cleanUp();
    /*
     * Create an intent to launch the activity to play the game.
     */
    Intent intent = new Intent(this, FrozenBubble.class);
    intent.putExtra("myPlayerId", (int)     myPlayerId);
    intent.putExtra("numPlayers", (int)     numPlayers);
    intent.putExtra("opponentId", (int)     opponentId);
    intent.putExtra("gameLocale", (int)     gameLocale);
    intent.putExtra("arcadeGame", (boolean) arcadeGame);
    intent.putExtra("playerSave", (boolean) playerSave);
    if (playerSave && (continueSlot != null)) {
      intent.putExtra("saveSlot", continueSlot);
    }
    startActivity(intent);
    /*
     * Terminate the splash screen activity.
     */
    finish();
  }

  /**
   * Start the game without setting any intent data.  The game will use
   * default, existing, or saved values depending on whether the
   * application is already running or is passed a bundle.
   */
  /** Play today's Daily Puzzle (see DailyPuzzle). */
  private void startDailyPuzzle() {
    finished = true;
    cleanUp();
    String date = DailyPuzzle.today();
    Intent intent = new Intent(this, FrozenBubble.class);
    // The editor action: a running game screen takes the new level.
    intent.setAction(FrozenBubble.EDITORACTION);
    intent.putExtra("levels", DailyPuzzle.levelData(date));
    intent.putExtra("startingLevel", 0);
    intent.putExtra(DailyPuzzle.EXTRA_DATE, date);
    startActivity(intent);
    finish();
  }

  private void startFrozenBubble() {
    finished = true;
    /*
     * Since the default game activity creates its own player,
     * destroy the current player.
     */
    cleanUp();
    /*
     * Create an intent to launch the activity to play the game.
     */
    Intent intent = new Intent(this, FrozenBubble.class);
    startActivity(intent);
    /*
     * Terminate the splash screen activity.
     */
    finish();
  }

  private void startHomeScreen() {
    if (!homeShown) {
      homeShown = true;
      setBackgroundImage(GameView.chooseArt(this, R.drawable.home_screen_hd, R.drawable.home_screen));
      setContentView(myLayout);
      myLayout.setFocusable(true);
      myLayout.setFocusableInTouchMode(true);
      myLayout.requestFocus();
      displayPage(pageSelected);
      // The version, small, in the picture's lower right corner.
      myImageView.setCornerText(
          "v" + org.jfedor.frozenbubble.BuildConfig.VERSION_NAME);

      /*
       * Create a sound manager to play sound effects.
       */
      mSoundManager = new SoundManager(this);

      /*
       * Load game sound effects.
       */
      mSoundManager.loadSound("stick", R.raw.stick );

      /*
       * Create a new music player to play the home screen music.
       */
      myModPlayer =
          new ModPlayer(this,
                        R.raw.introzik,
                        PlayerThread.LOOP_SONG_FOREVER,
                        myPreferences.musicOn,
                        false);
      /*
       * First start: language, name, and Bluetooth permission.
       */
      if (FirstRunSetup.isNeeded(this)) {
        myLayout.post(this::startFirstRunSetup);
      }
      scheduleDemo();
    }
  }

  private static final int REQUEST_BLUETOOTH_SETUP = 1003;

  private void startFirstRunSetup() {
    new FirstRunSetup(this, new FirstRunSetup.Host() {
      @Override
      public void click() {
        if (mSoundManager != null) {
          mSoundManager.playSound("stick", R.raw.stick);
        }
      }
      @Override
      public void showPopup(AlertDialog dialog) {
        showOverDimmedMenu(dialog);
      }
      @Override
      public void reloadForLanguage() {
        HomeScreen.this.reloadForLanguage();
      }
      @Override
      public void requestBluetoothPermission() {
        if (android.os.Build.VERSION.SDK_INT >=
            android.os.Build.VERSION_CODES.S) {
          requestPermissions(
              new String[] { android.Manifest.permission.BLUETOOTH_CONNECT },
              REQUEST_BLUETOOTH_SETUP);
        }
      }
    }).start();
  }

  private void startPreferencesScreen() {
    Intent intent = new Intent(this, PreferencesActivity.class);
    startActivity(intent);
  }
}
