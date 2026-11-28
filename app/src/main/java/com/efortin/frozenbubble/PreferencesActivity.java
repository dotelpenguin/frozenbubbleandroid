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

import static com.efortin.frozenbubble.OptionsMenus.*;

import org.jfedor.frozenbubble.BubbleSprite;
import org.jfedor.frozenbubble.FrozenBubble;
import org.jfedor.frozenbubble.GameView;
import org.jfedor.frozenbubble.LevelManager;
import org.jfedor.frozenbubble.R;
import org.jfedor.frozenbubble.SoundManager;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

/**
 * The Options screen, in the style of the home screen menu: a short
 * menu of categories, each opening a see-through popup of bubble
 * buttons that show and change their setting (see {@link OptionsMenus},
 * shared with the in-game Options menu).
 * <p>Settings are stored in the same shared preferences, under the same
 * keys, as the old settings list, so existing settings carry over.
 */
public class PreferencesActivity extends Activity
    implements OptionsMenus.Host {

  private static final int REQUEST_MUSIC_FOLDER = 2001;
  private static final int REQUEST_BACKUP       = 2002;
  private static final int REQUEST_RESTORE      = 2003;

  private SharedPreferences sp;
  private SoundManager      mSoundManager;
  private OptionsMenus      menus;
  /** The main Options menu, hidden while a category popup is open. */
  private View              mainMenu = null;

  public static Preferences getDefaultPrefs(SharedPreferences sp) {
    Preferences prefs = new Preferences();
    prefs.bluetooth  =  sp.getInt("bluetooth", 0);
    prefs.collision  =  sp.getInt(KEY_COLLISION, BubbleSprite.MIN_PIX);
    prefs.compressor =  sp.getBoolean(KEY_COMPRESSOR, false);
    prefs.difficulty =  sp.getInt(KEY_DIFFICULTY, LevelManager.NORMAL);
    prefs.dontRushMe = !sp.getBoolean(KEY_RUSH_ME, true);
    prefs.fullscreen =  sp.getBoolean(KEY_FULLSCREEN, true);
    prefs.colorMode  =  sp.getBoolean(KEY_COLORBLIND, FrozenBubble.GAME_NORMAL);
    prefs.musicOn    =  sp.getBoolean(KEY_MUSIC, true);
    prefs.soundOn    =  sp.getBoolean(KEY_SOUND, true);
    prefs.targetMode =  Integer.valueOf(sp.getString(KEY_TARGETING,
        Integer.toString(FrozenBubble.POINT_TO_SHOOT)));

    return prefs;
  }

  public static void saveDefaultPreferences(Preferences prefs,
                                            SharedPreferences sp) {
    SharedPreferences.Editor editor = sp.edit();
    editor.putInt    ("bluetooth",       prefs.bluetooth );
    editor.putInt    (KEY_COLLISION,     prefs.collision );
    editor.putBoolean(KEY_COMPRESSOR,    prefs.compressor);
    editor.putInt    (KEY_DIFFICULTY,    prefs.difficulty);
    editor.putBoolean(KEY_RUSH_ME,      !prefs.dontRushMe);
    editor.putBoolean(KEY_FULLSCREEN,    prefs.fullscreen);
    editor.putBoolean(KEY_COLORBLIND,    prefs.colorMode );
    editor.putBoolean(KEY_MUSIC,         prefs.musicOn   );
    editor.putBoolean(KEY_SOUND,         prefs.soundOn   );
    editor.putString (KEY_TARGETING,     Integer.toString(prefs.targetMode));
    editor.commit();
  }

  @Override
  protected void attachBaseContext(android.content.Context base) {
    // Show the language chosen in Options (or the phone's).
    super.attachBaseContext(com.efortin.frozenbubble.LocaleHelper.wrap(base));
  }

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    BackKey.handle(this, this::closeOptions);
    requestWindowFeature(Window.FEATURE_NO_TITLE);
    sp = Prefs.get(this);
    applyFullscreen();

    mSoundManager = new SoundManager(this);
    mSoundManager.loadSound("stick", R.raw.stick);
    menus = new OptionsMenus(this, this);

    // The home screen art behind the menu, as on the home screen.
    FrameLayout root = new FrameLayout(this);
    ImageView art = new ImageView(this);
    art.setBackgroundColor(Color.BLACK);
    art.setImageResource(GameView.chooseArt(this, R.drawable.home_screen_hd,
                                            R.drawable.home_screen));
    root.addView(art, new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.MATCH_PARENT));

    final Runnable backToMain = () -> mainMenu.setVisibility(View.VISIBLE);
    // Two columns, like the home menu, with Back centred under them.
    LinearLayout menu = MenuButtons.grid(this, new Button[] {
        MenuButtons.create(this, R.string.opt_music_sound,
                           v -> { openCategory(); menus.showMusicMenu(backToMain); }),
        MenuButtons.create(this, R.string.opt_display,
                           v -> { openCategory(); menus.showDisplayMenu(backToMain); }),
        MenuButtons.create(this, R.string.opt_controls,
                           v -> { openCategory(); menus.showControlsMenu(backToMain); }),
        MenuButtons.create(this, R.string.opt_gameplay,
                           v -> { openCategory(); menus.showGameplayMenu(backToMain); }),
        MenuButtons.create(this, R.string.opt_effects,
                           v -> { openCategory(); menus.showEffectsMenu(backToMain); }),
        MenuButtons.create(this, R.string.opt_language,
                           v -> { openCategory(); menus.showLanguageMenu(backToMain); }),
        MenuButtons.create(this, R.string.opt_backup_menu,
                           v -> { openCategory(); menus.showBackupMenu(backToMain); }) },
        MenuButtons.create(this, R.string.back,
                           v -> { click(); closeOptions(); }));
    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    FrameLayout center = new FrameLayout(this);
    center.addView(menu, new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.WRAP_CONTENT,
        FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
    scroll.addView(center, new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.WRAP_CONTENT));
    mainMenu = scroll;
    root.addView(scroll, new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT,
        FrameLayout.LayoutParams.MATCH_PARENT));
    setContentView(root);
  }

  /** Only the category popup shows, not the main menu behind it. */
  private void openCategory() {
    click();
    mainMenu.setVisibility(View.INVISIBLE);
  }

  @Override
  protected void onPause() {
    super.onPause();
    if (mSoundManager != null)
      mSoundManager.onPause();
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (mSoundManager != null)
      mSoundManager.onResume();
    applyFullscreen();
  }

  @Override
  protected void onDestroy() {
    super.onDestroy();
    if (mSoundManager != null) {
      mSoundManager.cleanUp();
      mSoundManager = null;
    }
  }

  @Override
  public boolean onKeyDown(int keyCode, KeyEvent msg) {
    if (BackKey.isLegacy(keyCode)) {
      closeOptions();
      return true;
    }
    return super.onKeyDown(keyCode, msg);
  }

  /** Apply the chosen options and return to the previous screen. */
  private void closeOptions() {
    FrozenBubble.setPrefs(getDefaultPrefs(sp));
    finish();
  }

  private void applyFullscreen() {
    SystemUi.apply(this, sp.getBoolean(KEY_FULLSCREEN, true));
  }

  /*
   * OptionsMenus.Host
   */

  @Override
  public void click() {
    if (mSoundManager != null)
      mSoundManager.playSound("stick", R.raw.stick);
  }

  @Override
  public void onSettingChanged(String key) {
    if (KEY_FULLSCREEN.equals(key))
      applyFullscreen();
    else if (LocaleHelper.KEY_LANGUAGE.equals(key))
      // Show this screen in the new language (the home screen reloads
      // itself when it comes back; a game uses it from the next game).
      getWindow().getDecorView().post(() -> {
        menus.closeOpenMenu();
        recreate();
      });
  }

  @Override
  public boolean pickMusicFolder() {
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
    /*
     * Open the picker in the phone's Music folder (or the folder chosen
     * before).  Otherwise it may open in Recent or a media category such
     * as Audio, where no folder can be chosen ("Can't use this folder").
     */
    if (android.os.Build.VERSION.SDK_INT >= 26) {
      android.net.Uri start = CustomMusic.getFolder(this);
      intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,
          (start != null)
              ? android.provider.DocumentsContract.buildDocumentUriUsingTree(start,
                    android.provider.DocumentsContract.getTreeDocumentId(start))
              : android.net.Uri.parse(
          "content://com.android.externalstorage.documents/document/primary%3AMusic"));
    }
    try {
      startActivityForResult(intent, REQUEST_MUSIC_FOLDER);
    } catch (ActivityNotFoundException e) {
      Toast.makeText(this, R.string.opt_no_picker, Toast.LENGTH_LONG).show();
    }
    return true;
  }

  /** Save a backup: Android's Save dialog, then write it. */
  @Override
  public boolean backUp() {
    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType(BackupRestore.MIME);
    intent.putExtra(Intent.EXTRA_TITLE, BackupRestore.suggestedName());
    try {
      startActivityForResult(intent, REQUEST_BACKUP);
    } catch (ActivityNotFoundException e) {
      Toast.makeText(this, R.string.opt_no_file_picker, Toast.LENGTH_LONG).show();
    }
    return true;
  }

  /** Restore a backup: pick the file, check it, ask, then restore. */
  @Override
  public boolean restoreBackup() {
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    // Android's picker can't filter by file name, only by type, and a
    // .fbhd file has no type of its own: it shows as a plain binary
    // file (application/octet-stream).  Showing only those hides photos,
    // music, documents and the like; a wrong file is refused after.
    intent.setType(BackupRestore.MIME);
    try {
      startActivityForResult(intent, REQUEST_RESTORE);
    } catch (ActivityNotFoundException e) {
      Toast.makeText(this, R.string.opt_no_file_picker, Toast.LENGTH_LONG).show();
    }
    return true;
  }

  private void writeBackup(final Uri uri) {
    final android.content.Context app = getApplicationContext();
    new Thread(() -> {
      boolean ok;
      try (java.io.OutputStream out =
               app.getContentResolver().openOutputStream(uri, "wt")) {
        if (out == null) {
          throw new java.io.IOException("no stream");
        }
        BackupRestore.write(app, out);
        ok = true;
      } catch (java.io.IOException | RuntimeException e) {
        ok = false;
      }
      final boolean done = ok;
      runOnUiThread(() -> Toast.makeText(app,
          done ? R.string.backup_done : R.string.backup_failed,
          Toast.LENGTH_LONG).show());
    }, "FB-backup").start();
  }

  private void readBackup(final Uri uri) {
    final android.content.Context app = getApplicationContext();
    new Thread(() -> {
      BackupRestore.Backup backup = null;
      int error = 0;
      try (java.io.InputStream in = app.getContentResolver().openInputStream(uri)) {
        if (in == null) {
          throw new java.io.IOException("no stream");
        }
        backup = BackupRestore.read(app, in);
      } catch (BackupRestore.NotABackupException e) {
        error = R.string.restore_bad;
      } catch (java.io.IOException | RuntimeException e) {
        error = R.string.restore_failed;
      }
      final BackupRestore.Backup found = backup;
      final int why = error;
      runOnUiThread(() -> {
        if (isFinishing()) {
          return;
        }
        if (found == null) {
          Toast.makeText(app, why, Toast.LENGTH_LONG).show();
          return;
        }
        String when = java.text.DateFormat.getDateTimeInstance(
            java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
            .format(new java.util.Date(found.created));
        menus.confirmRestore(when, () -> applyBackup(found));
      });
    }, "FB-restore").start();
  }

  /** Restore, then start the menus again with the restored settings. */
  private void applyBackup(final BackupRestore.Backup backup) {
    final android.content.Context app = getApplicationContext();
    new Thread(() -> {
      boolean ok;
      try {
        BackupRestore.restore(app, backup);
        ok = true;
      } catch (java.io.IOException | RuntimeException e) {
        ok = false;
      }
      final boolean done = ok;
      runOnUiThread(() -> {
        Toast.makeText(app, done ? R.string.backup_restored
                                 : R.string.restore_failed,
                       Toast.LENGTH_LONG).show();
        if (done) {
          menus.closeOpenMenu();
          Intent home = new Intent(app, HomeScreen.class);
          home.putExtra("startHomeScreen", true);
          home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK);
          startActivity(home);
          finish();
        }
      });
    }, "FB-restore").start();
  }

  @Override
  public void placePopup(Window window) {
    // Centered on the screen.
  }

  /*
   * Credits.
   */

  /*
   * Custom music folder.
   */

  @Override
  protected void onActivityResult(int requestCode, int resultCode,
                                  Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    if ((requestCode == REQUEST_BACKUP) || (requestCode == REQUEST_RESTORE)) {
      if ((resultCode == RESULT_OK) && (data != null) && (data.getData() != null)) {
        if (requestCode == REQUEST_BACKUP)
          writeBackup(data.getData());
        else
          readBackup(data.getData());
      }
      return;
    }
    if (requestCode != REQUEST_MUSIC_FOLDER) {
      return;
    }
    if ((resultCode == RESULT_OK) && (data != null) && (data.getData() != null)) {
      Uri folder = data.getData();
      CustomMusic.setFolder(this, folder);
      sp.edit().putBoolean(CustomMusic.KEY_ON, true).apply();
      int count = CustomMusic.listSongs(this, folder).size();
      String name = CustomMusic.describeFolder(this, folder);
      Toast.makeText(this, (count == 0) ?
          getString(R.string.music_no_songs, name) :
          getResources().getQuantityString(R.plurals.music_songs_found,
                                           count, name, count),
          Toast.LENGTH_LONG).show();
    }
    else if (CustomMusic.getFolder(this) == null) {
      // Picker cancelled and there is still no folder: switch back off.
      sp.edit().putBoolean(CustomMusic.KEY_ON, false).apply();
    }
    menus.refresh();
  }
}
