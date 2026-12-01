/*
 *                 [[ Frozen-Bubble ]]
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * version 2 or 3, as published by the Free Software Foundation.
 */

package com.efortin.frozenbubble;

import org.jfedor.frozenbubble.BubbleSprite;
import org.jfedor.frozenbubble.Effects;
import org.jfedor.frozenbubble.FrozenBubble;
import org.jfedor.frozenbubble.GameView;
import org.jfedor.frozenbubble.LevelManager;
import org.jfedor.frozenbubble.R;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The bubble-style option popups (Music & Sound, Display, Controls,
 * Gameplay), shared by the Options screen and the in-game Options menu.
 * <p>Each category is a see-through popup of home-screen-style buttons
 * that show and change their setting; sliders open their own popup.
 * Settings are saved to the shared preferences and applied to the game
 * straight away.
 */
public class OptionsMenus {

  public static final String KEY_COLLISION   = "collision_option";
  public static final String KEY_COMPRESSOR  = "compressor_option";
  public static final String KEY_DIFFICULTY  = "difficulty_option";
  public static final String KEY_RUSH_ME     = "rush_me_option";
  public static final String KEY_FULLSCREEN  = "fullscreen_option";
  public static final String KEY_COLORBLIND  = "colorblind_option";
  public static final String KEY_MUSIC       = "play_music_option";
  public static final String KEY_SOUND       = "sound_effects_option";
  public static final String KEY_TARGETING   = "targeting_option";
  /** Show the best score on a one player game's playfield. */
  public static final String KEY_SHOW_BEST   = "show_best_option";

  private static final int COLLISION_MAX  = 29;

  /** What the screen showing these popups provides. */
  public interface Host {
    /** Play the menu click sound. */
    void click();
    /** A setting changed; it is already saved and applied. */
    void onSettingChanged(String key);
    /**
     * Open the music folder picker, or <code>false</code> if this screen
     * can't (the in-game menu).
     */
    boolean pickMusicFolder();
    /**
     * Position a popup window, e.g. below the game's PAUSE panel, or do
     * nothing to center it.
     */
    void placePopup(Window window);
    /**
     * <code>true</code> for the in-game menu, where some options (like
     * resetting level progress) are left out.
     */
    default boolean inGame() {
      return false;
    }
    /** <code>true</code> during a network (Wi-Fi / Bluetooth) game. */
    default boolean networkGame() {
      return false;
    }
    /** Save a backup (pick where); false if this screen can't. */
    default boolean backUp() {
      return false;
    }
    /** Restore a backup (pick the file); false if this screen can't. */
    default boolean restoreBackup() {
      return false;
    }
    /** Restart the current game with the changed settings. */
    default void restartGame() {
    }
    /**
     * <code>false</code> if the option doesn't affect the game being
     * played (e.g. Difficulty during a Puzzle game), so no restart.
     */
    default boolean affectsCurrentGame(String key) {
      return true;
    }
  }

  /*
   * Options that only take effect in a new game.  Changed in game, they
   * ask first and then restart the game.
   */
  private static final java.util.Set<String> RESTART_KEYS =
      new java.util.HashSet<String>(java.util.Arrays.asList(
          KEY_DIFFICULTY, KEY_COMPRESSOR,
          GameView.KEY_GPU_RENDERING, GameView.KEY_ORIGINAL_ART));

  /**
   * Apply a change: straight away, or, for an option that needs a new
   * game while one is being played, after asking, followed by a restart.
   * During a network game such options can't be changed (restarting one
   * phone would put the two out of step).
   */
  private boolean needsRestart(String key) {
    return host.inGame() && RESTART_KEYS.contains(key) &&
           host.affectsCurrentGame(key);
  }

  private void applyChange(String key, Runnable apply) {
    if (!needsRestart(key)) {
      apply.run();
      return;
    }
    if (host.networkGame()) {
      toast(R.string.restart_network);
      return;
    }
    showConfirm(R.string.restart_title, R.string.restart_message,
                R.string.restart_button, () -> {
      apply.run();
      closeOpenMenu();
      host.restartGame();
    });
  }

  /** One button in a category popup. */
  /**
   * A row of a settings panel.  Its label is "Name: value", with an
   * optional note on a second line ("Name: value\nnote").
   */
  public interface Item {
    CharSequence label();
    void         onTap();
    /** <code>false</code> to grey the button out. */
    default boolean enabled() {
      return true;
    }
    /** What holding the button does (null: nothing). */
    default Runnable onHold() {
      return null;
    }
    /** On or off for an on/off setting (a switch), else null. */
    default Boolean checked() {
      return null;
    }
  }

  private final Activity          activity;
  private final Host              host;
  private final SharedPreferences sp;

  /** Refreshes the button labels of the open category popup, if any. */
  private Runnable    refreshOpenMenu = null;
  /** The open category popup, hidden while a slider popup is open. */
  private AlertDialog openMenu        = null;

  public OptionsMenus(Activity activity, Host host) {
    this.activity = activity;
    this.host     = host;
    this.sp       = Prefs.get(activity);
  }

  /** Close the open category popup (e.g. before the screen reloads). */
  public void closeOpenMenu() {
    if (openMenu != null) {
      openMenu.setOnDismissListener(null);
      openMenu.dismiss();
      openMenu = null;
      refreshOpenMenu = null;
    }
  }

  /** Relabel the open popup's buttons, e.g. after the folder picker. */
  public void refresh() {
    folderSummary = null;   // the music folder may have changed
    if (refreshOpenMenu != null)
      refreshOpenMenu.run();
  }

  /*
   * Category popups.  onClose runs when the popup is closed, so the
   * caller can show its own menu again.
   */

  public void showMusicMenu(Runnable onClose) {
    showMenu(onClose, R.string.opt_music_sound, null,
        toggle(R.string.opt_music, KEY_MUSIC, true, null),
        toggle(R.string.opt_sound, KEY_SOUND, true, null),
        toggle(R.string.opt_my_music, CustomMusic.KEY_ON, false, () -> {
          // Turned on with no folder yet: go straight to the picker.
          if (sp.getBoolean(CustomMusic.KEY_ON, false) &&
              (CustomMusic.getFolder(activity) == null)) {
            if (!host.pickMusicFolder()) {
              sp.edit().putBoolean(CustomMusic.KEY_ON, false).apply();
              toast(R.string.opt_folder_from_home);
            }
          }
        }),
        new Item() {
          public CharSequence label() {
            // "Choose Music Folder" with the folder and its song count
            // below it in smaller text.
            return withNote(activity.getString(R.string.opt_choose_folder),
                            folderSummary());
          }
          public void onTap() {
            if (!host.pickMusicFolder())
              toast(R.string.opt_folder_from_home);
          }
        });
  }

  /**
   * "Applies from the next game" after changing GPU Rendering or Original
   * Art on the home screen's Options (in game, the game restarts).
   */
  private Runnable nextGameNote() {
    return host.inGame() ? null : () -> toast(R.string.opt_next_game_note);
  }

  /** A button label with a second, smaller line under it. */
  private static CharSequence withNote(String label, String note) {
    android.text.SpannableStringBuilder text =
        new android.text.SpannableStringBuilder(label + "\n" + note);
    int start = label.length() + 1;
    text.setSpan(new android.text.style.RelativeSizeSpan(0.72f),
                 start, text.length(),
                 android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    text.setSpan(new android.text.style.StyleSpan(Typeface.NORMAL),
                 start, text.length(),
                 android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    return text;
  }

  /** Cached "Mods – 23 songs" (counting songs reads the folder). */
  private String folderSummary = null;

  private String folderSummary() {
    if (folderSummary == null) {
      android.net.Uri folder = CustomMusic.getFolder(activity);
      if (folder == null) {
        folderSummary = activity.getString(R.string.folder_none);
      }
      else {
        int count = CustomMusic.listSongs(activity, folder).size();
        folderSummary = activity.getResources().getQuantityString(
            R.plurals.music_folder_songs, count,
            CustomMusic.describeFolder(activity, folder), count);
      }
    }
    return folderSummary;
  }

  public void showDisplayMenu(Runnable onClose) {
    showMenu(onClose, R.string.opt_display, null,
        toggle(R.string.opt_fullscreen, KEY_FULLSCREEN, true, null),
        toggle(R.string.opt_gpu, GameView.KEY_GPU_RENDERING, true, nextGameNote()),
        toggle(R.string.opt_original_art, GameView.KEY_ORIGINAL_ART, false,
               nextGameNote()),
        toggle(R.string.opt_colorblind, KEY_COLORBLIND,
               FrozenBubble.GAME_NORMAL, null));
  }

  public void showControlsMenu(Runnable onClose) {
    final String[] modes =
        activity.getResources().getStringArray(R.array.shoot_mode_array);
    showMenu(onClose, R.string.opt_controls, null,
        new Item() {
          public String label() {
            int mode = targetMode();
            String name = ((mode >= 0) && (mode < modes.length)) ?
                modes[mode] : modes[FrozenBubble.POINT_TO_SHOOT];
            return activity.getString(R.string.opt_targeting) + ": " + name;
          }
          public void onTap() {
            int mode = (targetMode() + 1) % modes.length;
            sp.edit().putString(KEY_TARGETING, Integer.toString(mode)).apply();
            changed(KEY_TARGETING);
          }
        },
        slider(R.string.opt_sensitivity, KEY_COLLISION,
               BubbleSprite.MIN_PIX, COLLISION_MAX, BubbleSprite.MIN_PIX,
               R.string.opt_sensitivity_value, R.string.opt_sensitivity_help));
  }

  /** The High Scores popup (Puzzle, Arcade and Vs CPU tabs). */
  public void showHighScores(Runnable onClose) {
    new HighScores(activity, host::click, this::showSeeThrough).show(onClose);
  }

  public void showGameplayMenu(Runnable onClose) {
    java.util.List<Item> items = new java.util.ArrayList<Item>();
    items.add(new Item() {
      public String label() {
        return activity.getString(R.string.opt_player_name) + ": " +
            PlayerName.get(activity);
      }
      public void onTap() {
        showNameEditor();
      }
    });
    // (Difficulty is chosen when a new Arcade game starts.)
    items.add(toggle(R.string.opt_hurry, KEY_RUSH_ME, true, null));
    items.add(toggle(R.string.opt_compressor, KEY_COMPRESSOR, false, null));
    items.add(toggle(R.string.opt_show_best, KEY_SHOW_BEST, true, null));
    items.add(toggle(R.string.opt_demo, DemoMode.KEY, true, null));
    if (!host.inGame()) {
      // Not offered mid-game: the game being played would save its
      // level back over the reset.
      items.add(action(R.string.opt_reset_progress, () -> showConfirm(
          R.string.reset_confirm_title, R.string.reset_confirm_message,
          R.string.reset_confirm_button, () -> {
            FrozenBubble.resetPuzzleProgress(activity);
            toast(R.string.reset_done);
          })));
    }
    showMenu(onClose, R.string.opt_gameplay, null, items.toArray(new Item[0]));
  }

  /**
   * Options › Backup (only on the home screen's Options: a game being
   * played would save over a restore).
   */
  public void showBackupMenu(Runnable onClose) {
    showMenu(onClose, R.string.opt_backup_menu, null,
        action(R.string.opt_backup, () -> {
          if (!host.backUp())
            toast(R.string.backup_failed);
        }),
        action(R.string.opt_restore, () -> {
          if (!host.restoreBackup())
            toast(R.string.restore_failed);
        }));
  }

  /**
   * Ask before doing something that can't be undone: a title, a message,
   * and the action's button with Cancel, in place of the category popup.
   */
  private void showConfirm(int titleId, int messageId, int okId,
                           final Runnable onOk) {
    showConfirm(titleId, activity.getString(messageId), okId, onOk);
  }

  /** Ask before something that can't be undone (title, message, OK). */
  public void confirm(int titleId, CharSequence message, int okId, Runnable onOk) {
    showConfirm(titleId, message, okId, onOk);
  }

  /** Ask before restoring a backup made on <code>when</code>. */
  public void confirmRestore(String when, Runnable onOk) {
    showConfirm(R.string.restore_title,
                activity.getString(R.string.restore_message, when),
                R.string.restore_button, onOk);
  }

  private void showConfirm(int titleId, CharSequence messageText, int okId,
                           final Runnable onOk) {
    final AlertDialog dialog = new AlertDialog.Builder(activity).create();
    LinearLayout box = new LinearLayout(activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = (int) (12 * activity.getResources().getDisplayMetrics().density);
    box.setPadding(pad, pad, pad, 0);
    TextView title = new TextView(activity);
    styleText(title, 22);
    title.setText(titleId);
    box.addView(title);
    TextView message = new TextView(activity);
    styleText(message, 15);
    message.setTypeface(null, Typeface.NORMAL);
    message.setText(messageText);
    message.setPadding(pad, pad, pad, 0);
    box.addView(message);
    Button ok = MenuButtons.create(activity, okId, v -> {
      host.click();
      dialog.dismiss();
      onOk.run();
    });
    Button cancel = MenuButtons.create(activity, R.string.cancel, v -> {
      host.click();
      dialog.dismiss();
    });
    box.addView(MenuButtons.column(activity, ok, cancel));
    dialog.setView(scrolling(box));
    final AlertDialog under = openMenu;
    if (under != null)
      under.hide();
    dialog.setOnDismissListener(d -> {
      if ((under != null) && (openMenu == under)) {
        refresh();
        under.show();
      }
    });
    showSeeThrough(dialog);
  }

  /**
   * Edit the player's name (recorded with high scores): a name field
   * with Done / Cancel, in place of the category popup.
   */
  private void showNameEditor() {
    final AlertDialog dialog = new AlertDialog.Builder(activity).create();
    LinearLayout box = new LinearLayout(activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = (int) (12 * activity.getResources().getDisplayMetrics().density);
    box.setPadding(pad, pad, pad, 0);
    TextView title = new TextView(activity);
    styleText(title, 22);
    title.setText(R.string.opt_player_name);
    box.addView(title);
    final android.widget.EditText edit =
        PlayerName.makeEditor(activity, PlayerName.get(activity));
    box.addView(edit);
    Button done = MenuButtons.create(activity, R.string.opt_done, v -> {
      host.click();
      PlayerName.set(activity, edit.getText().toString());
      dialog.dismiss();
    });
    Button cancel = MenuButtons.create(activity, R.string.cancel, v -> {
      host.click();
      dialog.dismiss();
    });
    box.addView(MenuButtons.column(activity, done, cancel));
    dialog.setView(scrolling(box));
    // Only this popup shows; its category popup comes back after.
    final AlertDialog under = openMenu;
    if (under != null)
      under.hide();
    dialog.setOnDismissListener(d -> {
      if ((under != null) && (openMenu == under)) {
        refresh();
        under.show();
      }
    });
    showSeeThrough(dialog);
  }

  /**
   * Options &rarr; Language: the phone's language, or one the game is
   * translated into, each named in its own language.  The current choice
   * is marked.
   */
  public void showLanguageMenu(Runnable onClose) {
    Item[] items = new Item[LocaleHelper.TAGS.length];
    for (int i = 0; i < items.length; i++) {
      final String tag  = LocaleHelper.TAGS[i];
      final String name = LocaleHelper.NAMES[i];
      items[i] = new Item() {
        public String label() {
          String text = (name != null) ? name
                                       : activity.getString(R.string.lang_system);
          return tag.equals(LocaleHelper.getLanguage(activity)) ?
              "\u25CF " + text : text;
        }
        public void onTap() {
          if (!tag.equals(LocaleHelper.getLanguage(activity))) {
            LocaleHelper.setLanguage(activity, tag);
            host.onSettingChanged(LocaleHelper.KEY_LANGUAGE);
          }
        }
      };
    }
    showMenu(onClose, R.string.opt_language, null, items);
  }

  public void showEffectsMenu(Runnable onClose) {
    showMenu(onClose, R.string.opt_effects, null,
        // Greyed out (and off) without GPU Rendering, which draws them
        // smoothly.
        toggle(R.string.fx_pop,     Effects.KEY_POP,     Effects.DEF_POP,     null,
               () -> Effects.gpuRendering(activity), R.string.fx_needs_gpu),
        toggle(R.string.fx_fade,    Effects.KEY_FADE,    Effects.DEF_FADE,    null,
               () -> Effects.gpuRendering(activity), R.string.fx_needs_gpu),
        toggle(R.string.fx_wobble,  Effects.KEY_WOBBLE,  Effects.DEF_WOBBLE,  null,
               () -> Effects.gpuRendering(activity), R.string.fx_needs_gpu),
        toggle(R.string.fx_shake,   Effects.KEY_SHAKE,   Effects.DEF_SHAKE,   null,
               () -> Effects.gpuRendering(activity), R.string.fx_needs_gpu),
        toggle(R.string.fx_trail,   Effects.KEY_TRAIL,   Effects.DEF_TRAIL,   null,
               () -> Effects.gpuRendering(activity), R.string.fx_needs_gpu),
        // Bubbles pulse with the music; hold it for its own settings.
        beatPulseItem(),
        // No guide with Point To Shoot: you tap where the shot goes.
        toggle(R.string.fx_guide,   Effects.KEY_GUIDE,   Effects.DEF_GUIDE,   null,
               () -> Effects.aimingUsed(activity), R.string.fx_needs_aiming),
        toggle(R.string.fx_vibrate, Effects.KEY_VIBRATE, Effects.DEF_VIBRATE, null));
  }

  private int targetMode() {
    try {
      return Integer.parseInt(sp.getString(KEY_TARGETING,
          Integer.toString(FrozenBubble.POINT_TO_SHOOT)));
    } catch (NumberFormatException e) {
      return FrozenBubble.POINT_TO_SHOOT;
    }
  }

  /** Apply the saved settings to the game, then tell the host. */
  private void changed(String key) {
    FrozenBubble.setPrefs(PreferencesActivity.getDefaultPrefs(sp));
    Effects.loadSettings(activity);
    host.onSettingChanged(key);
  }

  private void toast(int textId) {
    Toast.makeText(activity, textId, Toast.LENGTH_SHORT).show();
  }

  /**
   * A settings panel of the caller's own rows (e.g. the level editor's
   * Level Rules), in the style of the Options panels.
   */
  public void showPanel(Runnable onClose, int titleId, Item... items) {
    showMenu(onClose, titleId, null, items);
  }

  /** "Name: value" with a note under it, for an Item's label. */
  public static CharSequence rowLabel(String name, String value, String note) {
    String text = (value == null) ? name : name + ": " + value;
    return (note == null) ? text : withNote(text, note);
  }

  /** Ask for a line of text (e.g. a pack's name); <code>done</code> gets it. */
  public void showTextEditor(int titleId, String value,
                             final java.util.function.Consumer<String> done) {
    final AlertDialog dialog = new AlertDialog.Builder(activity).create();
    LinearLayout box = new LinearLayout(activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = (int) (12 * activity.getResources().getDisplayMetrics().density);
    box.setPadding(pad, pad, pad, 0);
    TextView title = new TextView(activity);
    styleText(title, 22);
    title.setText(titleId);
    box.addView(title);
    final android.widget.EditText edit = PlayerName.makeEditor(activity, value);
    edit.setHint(null);
    box.addView(edit);
    Button ok = MenuButtons.create(activity, R.string.opt_done, v -> {
      host.click();
      String text = edit.getText().toString().trim();
      dialog.dismiss();
      if (!text.isEmpty()) {
        done.accept(text);
      }
    });
    Button cancel = MenuButtons.create(activity, R.string.cancel, v -> {
      host.click();
      dialog.dismiss();
    });
    box.addView(MenuButtons.column(activity, ok, cancel));
    dialog.setView(scrolling(box));
    hideUnder(dialog);
    showSeeThrough(dialog);
  }

  /**
   * Choose a number with − and + (e.g. Max Shots).  <code>zeroId</code>
   * names the value 0 ("Off", "Auto"); <code>done</code> gets the choice.
   */
  public void showNumberPicker(int titleId, int value, final int max,
                               final int zeroId,
                               final java.util.function.IntConsumer done) {
    final AlertDialog dialog = new AlertDialog.Builder(activity).create();
    final float dp = activity.getResources().getDisplayMetrics().density;
    LinearLayout box = new LinearLayout(activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = (int) (12 * dp);
    box.setPadding(pad, pad, pad, 0);
    TextView title = new TextView(activity);
    styleText(title, 22);
    title.setText(titleId);
    box.addView(title);
    final int[] v = { Math.max(0, Math.min(max, value)) };
    final TextView shown = new TextView(activity);
    styleText(shown, 30);
    shown.setMinWidth((int) (110 * dp));
    final Runnable show = () -> shown.setText(
        (v[0] == 0) ? activity.getString(zeroId) : Integer.toString(v[0]));
    show.run();
    Button minus = MenuButtons.create(activity, "\u2212", b -> {
      host.click();
      v[0] = Math.max(0, v[0] - 1);
      show.run();
    });
    Button plus = MenuButtons.create(activity, "+", b -> {
      host.click();
      v[0] = Math.min(max, v[0] + 1);
      show.run();
    });
    for (Button b : new Button[] { minus, plus }) {
      b.setWidth((int) (b.getTextSize() * 3.5f));
    }
    LinearLayout row = new LinearLayout(activity);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER);
    row.addView(minus);
    row.addView(shown);
    row.addView(plus);
    box.addView(row);
    Button ok = MenuButtons.create(activity, R.string.opt_done, b -> {
      host.click();
      dialog.dismiss();
      done.accept(v[0]);
    });
    box.addView(MenuButtons.column(activity, ok));
    dialog.setView(scrolling(box));
    hideUnder(dialog);
    showSeeThrough(dialog);
  }

  /** Only this popup shows; the category popup under it comes back after. */
  private void hideUnder(AlertDialog dialog) {
    final AlertDialog under = openMenu;
    if (under != null)
      under.hide();
    dialog.setOnDismissListener(d -> {
      if ((under != null) && (openMenu == under)) {
        refresh();
        under.show();
      }
    });
  }

  /** A settings popup with no title. */
  private void showMenu(final Runnable onClose, final Item... items) {
    showMenu(onClose, 0, null, items);
  }

  /**
   * A settings popup: its title, then a panel with a row per item, then
   * Back.  An on/off setting's row has a switch; any other shows its
   * value on the right.  Tapping a row changes its setting (or opens its
   * own popup), and the rows update; holding a row does its hold action
   * (e.g. Beat Pulse's menu).  The popup stays open until Back.
   * @param titleId - the title (0: none).
   * @param header - a view shown at the top of the panel (e.g. a
   * preview), or null.
   */
  private void showMenu(final Runnable onClose, final int titleId,
                        final View header, final Item... items) {
    final AlertDialog dialog = new AlertDialog.Builder(activity).create();
    final float dp = activity.getResources().getDisplayMetrics().density;

    final LinearLayout panel = new LinearLayout(activity);
    panel.setOrientation(LinearLayout.VERTICAL);
    android.graphics.drawable.GradientDrawable bg =
        new android.graphics.drawable.GradientDrawable();
    bg.setColor(0xD10C285F);
    bg.setCornerRadius(18 * dp);
    bg.setStroke((int) (2 * dp), 0x73C8F4FF);
    panel.setBackground(bg);
    int pad = (int) (6 * dp);
    panel.setPadding(pad, pad, pad, pad);

    final View[] rows = new View[items.length];
    final Runnable refresh = new Runnable() {
      public void run() {
        // Rebuild the rows, keeping the focus where it was (keys, TV).
        int focused = -1;
        for (int i = 0; i < rows.length; i++) {
          if ((rows[i] != null) && rows[i].hasFocus()) {
            focused = i;
          }
        }
        panel.removeAllViews();
        if (header != null) {
          if (header.getParent() != null) {
            ((LinearLayout) header.getParent()).removeView(header);
          }
          panel.addView(header);
        }
        for (int i = 0; i < items.length; i++) {
          if (i > 0) {
            View line = new View(activity);
            line.setBackgroundColor(0x2EC8F4FF);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, (int) dp));
            lp.setMargins((int) (12 * dp), 0, (int) (12 * dp), 0);
            panel.addView(line, lp);
          }
          rows[i] = settingRow(items[i], this);
          panel.addView(rows[i]);
        }
        if ((focused >= 0) && rows[focused].isEnabled()) {
          rows[focused].requestFocus();
        }
      }
    };
    refresh.run();

    LinearLayout box = new LinearLayout(activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    int boxPad = (int) (10 * dp);
    box.setPadding(boxPad, boxPad, boxPad, boxPad);
    if (titleId != 0) {
      TextView title = new TextView(activity);
      styleText(title, 22);
      title.setText(titleId);
      LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
          LinearLayout.LayoutParams.WRAP_CONTENT,
          LinearLayout.LayoutParams.WRAP_CONTENT);
      tp.bottomMargin = (int) (8 * dp);
      box.addView(title, tp);
    }
    int screenW = activity.getResources().getDisplayMetrics().widthPixels;
    int panelW  = Math.min((int) (screenW * 0.88f), (int) (380 * dp));
    box.addView(panel, new LinearLayout.LayoutParams(
        panelW, LinearLayout.LayoutParams.WRAP_CONTENT));
    Button back = MenuButtons.create(activity, R.string.back, v -> {
      host.click();
      dialog.dismiss();
    });
    LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT,
        LinearLayout.LayoutParams.WRAP_CONTENT);
    bp.topMargin = (int) (14 * dp);
    box.addView(back, bp);

    dialog.setView(scrolling(box));
    dialog.setOnDismissListener(d -> {
      if (refreshOpenMenu == refresh)
        refreshOpenMenu = null;
      if (openMenu == dialog)
        openMenu = null;
      if (onClose != null)
        onClose.run();
    });
    refreshOpenMenu = refresh;
    openMenu        = dialog;
    showSeeThrough(dialog);
  }

  /**
   * Tell a screen reader whether a switch row is on: setChecked(int)
   * from Android 16, the older setChecked(boolean) before it.
   */
  @SuppressWarnings("deprecation")
  private static void setChecked(
      android.view.accessibility.AccessibilityNodeInfo info, boolean on) {
    if (android.os.Build.VERSION.SDK_INT >= 36) {
      info.setChecked(on ?
          android.view.accessibility.AccessibilityNodeInfo.CHECKED_STATE_TRUE :
          android.view.accessibility.AccessibilityNodeInfo.CHECKED_STATE_FALSE);
    }
    else {
      info.setChecked(on);   // Deprecated from Android 16.
    }
  }

  /**
   * One row of a settings panel: the setting's name (and a small note
   * under it), and on the right a switch for an on/off setting or the
   * value.  The labels come from the item's label: "Name: Value", a
   * second line for the note, "\u25CF " in front for the chosen one of a
   * list (the language).
   */
  private View settingRow(final Item item, final Runnable refresh) {
    final float dp = activity.getResources().getDisplayMetrics().density;
    String text = item.label().toString();
    String note = null;
    int nl = text.indexOf('\n');
    if (nl >= 0) {
      note = text.substring(nl + 1);
      text = text.substring(0, nl);
    }
    boolean chosen = text.startsWith("\u25CF ");
    if (chosen) {
      text = text.substring(2);
    }
    final Boolean checked = item.checked();
    String name  = text;
    String value = null;
    int colon = text.indexOf(": ");
    if (colon > 0) {
      name  = text.substring(0, colon);
      value = text.substring(colon + 2);
    }
    final boolean enabled = item.enabled();

    LinearLayout row = new LinearLayout(activity);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setMinimumHeight((int) (52 * dp));
    int hp = (int) (14 * dp), vp = (int) (6 * dp);
    row.setPadding(hp, vp, hp, vp);
    android.graphics.drawable.StateListDrawable states =
        new android.graphics.drawable.StateListDrawable();
    android.graphics.drawable.GradientDrawable lit =
        new android.graphics.drawable.GradientDrawable();
    lit.setColor(0x33FFFFFF);
    lit.setCornerRadius(12 * dp);
    states.addState(new int[] { android.R.attr.state_pressed }, lit);
    states.addState(new int[] { android.R.attr.state_focused }, lit);
    row.setBackground(states);

    LinearLayout words = new LinearLayout(activity);
    words.setOrientation(LinearLayout.VERTICAL);
    TextView nameView = new TextView(activity);
    styleText(nameView, 16);
    nameView.setGravity(Gravity.START);
    nameView.setText(name);
    words.addView(nameView);
    if (note != null) {
      TextView noteView = new TextView(activity);
      styleText(noteView, 12);
      noteView.setGravity(Gravity.START);
      noteView.setTypeface(null, Typeface.NORMAL);
      noteView.setTextColor(0xFFC8E6FF);
      noteView.setText(note);
      words.addView(noteView);
    }
    row.addView(words, new LinearLayout.LayoutParams(0,
        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

    String spoken;
    if (checked != null) {
      android.widget.Switch sw = new android.widget.Switch(activity);
      sw.setChecked(checked);
      sw.setClickable(false);
      sw.setFocusable(false);
      sw.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
      // Our own track and knob: the platform switch draws its track see-
      // through (30%), so "on" looked pale.  On: a solid bright green
      // track with a light rim; off: a dark grey-blue one.
      int[][] st = { { android.R.attr.state_checked }, {} };
      android.graphics.drawable.GradientDrawable track =
          new android.graphics.drawable.GradientDrawable();
      track.setCornerRadius(13 * dp);
      track.setSize((int) (48 * dp), (int) (26 * dp));
      track.setColor(new android.content.res.ColorStateList(st,
          new int[] { 0xFF2FD24F, 0xFF4A5878 }));
      track.setStroke((int) (1.5f * dp), new android.content.res.ColorStateList(st,
          new int[] { 0xFFB8FFC6, 0xFF8A9AB8 }));
      android.graphics.drawable.GradientDrawable knob =
          new android.graphics.drawable.GradientDrawable();
      knob.setShape(android.graphics.drawable.GradientDrawable.OVAL);
      knob.setSize((int) (20 * dp), (int) (20 * dp));
      knob.setColor(0xFFFFFFFF);
      knob.setStroke((int) (1 * dp), 0x40000000);
      sw.setThumbDrawable(new android.graphics.drawable.InsetDrawable(
          knob, (int) (3 * dp)));
      sw.setTrackDrawable(track);
      sw.setThumbTintList(null);
      sw.setTrackTintList(null);
      sw.setShowText(false);
      row.addView(sw);
      spoken = name + ", " + activity.getString(checked ? R.string.opt_on
                                                        : R.string.opt_off);
    }
    else {
      TextView right = new TextView(activity);
      styleText(right, 15);
      right.setTypeface(null, Typeface.NORMAL);
      right.setTextColor(chosen ? 0xFFFFD34D : 0xFF9FD8FF);
      right.setText(chosen ? "\u2713" : ((value != null) ? value + "  \u203A"
                                                        : "\u203A"));
      right.setMaxWidth((int) (170 * dp));
      row.addView(right);
      spoken = name + ((value != null) ? ", " + value : "");
    }
    row.setContentDescription((note != null) ? spoken + ", " + note : spoken);
    if (checked != null) {
      row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
        @Override
        public void onInitializeAccessibilityNodeInfo(View v,
            android.view.accessibility.AccessibilityNodeInfo info) {
          super.onInitializeAccessibilityNodeInfo(v, info);
          info.setClassName(android.widget.Switch.class.getName());
          info.setCheckable(true);
          setChecked(info, checked);
        }
      });
    }
    else if (chosen) {
      row.setSelected(true);
    }

    row.setEnabled(enabled);
    row.setAlpha(enabled ? 1f : 0.5f);
    row.setFocusable(enabled);
    row.setClickable(enabled);
    row.setOnClickListener(v -> {
      host.click();
      item.onTap();
      refresh.run();
    });
    row.setOnLongClickListener(v -> {
      Runnable hold = item.onHold();
      if (hold == null) {
        return false;
      }
      host.click();
      hold.run();
      return true;
    });
    return row;
  }

  /** Lets a popup scroll when it is taller than the screen (landscape). */
  private View scrolling(View content) {
    ScrollView scroll = new ScrollView(activity);
    scroll.addView(content);
    return scroll;
  }

  /** Setting buttons show a value too, so they are wider. */
  public static void widen(Button button) {
    button.setWidth((int) (button.getTextSize() * 13));
  }

  /** Show a popup with no dialog box: the buttons float over the screen. */
  public void showSeeThrough(AlertDialog dialog) {
    Window window = dialog.getWindow();
    if (window != null) {
      window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
      host.placePopup(window);
    }
    dialog.show();
  }

  private Item toggle(final int nameId, final String key,
                      final boolean def, final Runnable after) {
    return toggle(nameId, key, def, after, null, 0);
  }

  /**
   * A toggle that is greyed out while <code>available</code> is false,
   * with a small note under it saying why (<code>whyId</code>).
   */
  private Item toggle(final int nameId, final String key,
                      final boolean def, final Runnable after,
                      final java.util.function.BooleanSupplier available,
                      final int whyId) {
    return new Item() {
      public Boolean checked() {
        return sp.getBoolean(key, def);
      }
      public boolean enabled() {
        return (available == null) || available.getAsBoolean();
      }
      public CharSequence label() {
        String text = activity.getString(nameId) + ": " +
            activity.getString(sp.getBoolean(key, def) ? R.string.opt_on
                                                       : R.string.opt_off);
        return (enabled() || (whyId == 0)) ? text
            : withNote(text, activity.getString(whyId));
      }
      public void onTap() {
        applyChange(key, () -> {
          sp.edit().putBoolean(key, !sp.getBoolean(key, def)).apply();
          if (after != null)
            after.run();
          changed(key);
        });
      }
    };
  }

  /**
   * Beat Pulse: tap to turn it on or off; hold for the Beat Pulse menu
   * (Strength, Pulses, Timing).  "Hold for settings" shows under it.
   */
  private Item beatPulseItem() {
    final Item onOff = toggle(R.string.fx_beat, Effects.KEY_BEAT,
        Effects.beatDefault(activity), null,
        () -> Effects.gpuRendering(activity), R.string.fx_needs_gpu);
    return new Item() {
      public boolean enabled() {
        return onOff.enabled();
      }
      public CharSequence label() {
        return enabled() ? withNote(onOff.label().toString(),
                                    activity.getString(R.string.fx_hold_hint))
                         : onOff.label();
      }
      public Boolean checked() {
        return onOff.checked();
      }
      public void onTap() {
        onOff.onTap();
      }
      public Runnable onHold() {
        return enabled() ? OptionsMenus.this::showBeatMenu : null;
      }
    };
  }

  /**
   * The Beat Pulse menu, over the Effects menu (which comes back after):
   * Strength (Subtle, Normal, Strong), Pulses (Fewer, Normal, More: how
   * many bass hits count) and Timing (shows the pulses earlier or later).
   */
  private void showBeatMenu() {
    final AlertDialog under        = openMenu;
    final Runnable    underRefresh = refreshOpenMenu;
    if (under != null) {
      under.hide();
    }
    showMenu(() -> {
          openMenu        = under;
          refreshOpenMenu = underRefresh;
          if (under != null) {
            refresh();
            under.show();
          }
        },
        R.string.fx_beat, beatPreview(),
        cycle(R.string.fx_beat_strength, Effects.KEY_BEAT_STRENGTH,
              Effects.DEF_BEAT_STRENGTH,
              new int[] { R.string.fx_subtle, R.string.fx_normal, R.string.fx_strong }),
        cycle(R.string.fx_beat_pulses, Effects.KEY_BEAT_PULSES,
              Effects.DEF_BEAT_PULSES,
              new int[] { R.string.fx_fewer, R.string.fx_normal, R.string.fx_more }),
        slider(R.string.fx_beat_timing, Effects.KEY_BEAT_OFFSET,
               Effects.BEAT_OFFSET_MIN, Effects.BEAT_OFFSET_MAX, 0,
               R.string.fx_beat_timing_value, R.string.fx_beat_timing_help));
  }

  /**
   * The Beat Pulse menu's preview: bubbles pulsing to the music playing
   * now, with a note when there is no music to pulse to.
   */
  private View beatPreview() {
    LinearLayout box = new LinearLayout(activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    box.addView(new BeatPreviewView(activity));
    if (!sp.getBoolean(KEY_MUSIC, true)) {
      TextView note = new TextView(activity);
      styleText(note, 13);
      note.setTypeface(null, Typeface.NORMAL);
      note.setText(R.string.fx_preview_no_music);
      box.addView(note);
    }
    return box;
  }

  /** A button that steps through a few named values on each tap. */
  private Item cycle(final int nameId, final String key, final int def,
                     final int[] valueIds) {
    return new Item() {
      private int value() {
        return clamp(sp.getInt(key, def), 0, valueIds.length - 1);
      }
      public CharSequence label() {
        return activity.getString(nameId) + ": " +
               activity.getString(valueIds[value()]);
      }
      public void onTap() {
        sp.edit().putInt(key, (value() + 1) % valueIds.length).apply();
        changed(key);
      }
    };
  }

  private Item action(final int nameId, final Runnable run) {
    return new Item() {
      public String label() { return activity.getString(nameId); }
      public void   onTap() { run.run(); }
    };
  }

  /** A button showing a number setting, which opens a slider popup. */
  private Item slider(final int nameId, final String key, final int min,
                      final int max, final int def, final int valueFmtId,
                      final int helpId) {
    return new Item() {
      public String label() {
        int value = clamp(sp.getInt(key, def), min, max);
        // The button shows just the difficulty's name; the slider popup
        // adds the number of colours.
        return activity.getString(nameId) + ": " +
            ((valueFmtId == R.string.opt_difficulty_value)
             ? difficultyName(activity, value) : valueText(valueFmtId, value));
      }
      public void onTap() {
        showSlider(nameId, key, min, max, def, valueFmtId, helpId);
      }
    };
  }

  /** A slider's value as shown, e.g. "Normal (5 colors)". */
  private String valueText(int valueFmtId, int value) {
    if (valueFmtId == R.string.opt_difficulty_value) {
      return difficultyText(activity, value);
    }
    return activity.getString(valueFmtId, value);
  }

  /**
   * A difficulty (number of colours) with the name the game shows for
   * it: "Normal (5 colors)".
   */
  public static String difficultyText(android.content.Context context,
                                      int colours) {
    return context.getString(R.string.opt_difficulty_value,
                             difficultyName(context, colours),
                             LevelManager.colours(colours));
  }

  /** A difficulty's name: "Normal". */
  public static String difficultyName(android.content.Context context,
                                      int colours) {
    String[] names = context.getResources().getStringArray(R.array.difficulty_names);
    int i = clampDifficulty(colours) - LevelManager.EASY;
    return names[Math.min(names.length - 1, i)];
  }

  private static int clampDifficulty(int colours) {
    return Math.max(LevelManager.EASY, Math.min(LevelManager.LUDICROUS, colours));
  }

  private static int clamp(int v, int min, int max) {
    return Math.max(min, Math.min(max, v));
  }

  /**
   * A see-through popup with a slider, its value above it, and Done /
   * Cancel.  The setting only changes on Done.
   */
  private void showSlider(int nameId, final String key, final int min,
                          int max, int def, final int valueFmtId,
                          int helpId) {
    final AlertDialog dialog = new AlertDialog.Builder(activity).create();
    final float dp = activity.getResources().getDisplayMetrics().density;
    final String name = activity.getString(nameId);

    final TextView value = new TextView(activity);
    styleText(value, 22);
    final TextView help = new TextView(activity);
    styleText(help, 14);
    help.setTypeface(null, Typeface.NORMAL);
    help.setText(helpId);

    // A thick, high-contrast slider (res/layout/options_slider.xml).
    final SeekBar bar = (SeekBar) activity.getLayoutInflater()
        .inflate(R.layout.options_slider, null);
    bar.setMax(max - min);
    bar.setProgress(clamp(sp.getInt(key, def), min, max) - min);
    value.setText(name + ": " +
                  valueText(valueFmtId, bar.getProgress() + min));
    bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(SeekBar s, int progress, boolean user) {
        value.setText(name + ": " +
                      valueText(valueFmtId, progress + min));
      }
      public void onStartTrackingTouch(SeekBar s) {}
      public void onStopTrackingTouch(SeekBar s) {}
    });

    Button done = MenuButtons.create(activity, R.string.opt_done, v -> {
      host.click();
      final int chosen = bar.getProgress() + min;
      if (chosen == clamp(sp.getInt(key, def), min, max)) {
        dialog.dismiss();     // unchanged: nothing to apply or restart
        return;
      }
      if (needsRestart(key) && !host.networkGame()) {
        // The restart question replaces this popup.
        dialog.setOnDismissListener(null);
        dialog.dismiss();
      }
      else {
        dialog.dismiss();
      }
      applyChange(key, () -> {
        sp.edit().putInt(key, chosen).apply();
        changed(key);
      });
    });
    Button cancel = MenuButtons.create(activity, R.string.cancel, v -> {
      host.click();
      dialog.dismiss();
    });

    LinearLayout box = new LinearLayout(activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = (int) (12 * dp);
    box.setPadding(pad, pad, pad, 0);
    box.addView(value);
    LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(
        (int) (300 * dp), LinearLayout.LayoutParams.WRAP_CONTENT);
    barParams.topMargin    = (int) (16 * dp);
    barParams.bottomMargin = (int) (8 * dp);
    box.addView(bar, barParams);
    box.addView(help);
    box.addView(MenuButtons.column(activity, done, cancel));
    dialog.setView(scrolling(box));
    // Only the slider popup shows; its category popup comes back after.
    final AlertDialog under = openMenu;
    if (under != null)
      under.hide();
    dialog.setOnDismissListener(d -> {
      if ((under != null) && (openMenu == under)) {
        refresh();
        under.show();
      }
    });
    showSeeThrough(dialog);
  }

  /** White, bold, shadowed text, readable over the screen behind. */
  public static void styleText(TextView text, int sizeDp) {
    text.setTextSize(TypedValue.COMPLEX_UNIT_DIP, sizeDp);
    text.setTypeface(null, Typeface.BOLD);
    text.setTextColor(Color.WHITE);
    text.setShadowLayer(6, 2, 2, Color.BLACK);
    text.setGravity(Gravity.CENTER_HORIZONTAL);
  }
}
