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
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jfedor.frozenbubble.FrozenBubble;
import org.jfedor.frozenbubble.GameView;
import org.jfedor.frozenbubble.R;
import org.jfedor.frozenbubble.SoundManager;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Puzzle › My Levels: the player's own packs.  Switch packs with ◀ ▶
 * (hold the name to rename or delete it); tap a level to edit it, hold
 * it to play, copy, move or delete it; New Level opens the editor.  New
 * Pack, Share Pack, Import and Play Pack below.
 */
public class MyLevelsActivity extends Activity implements OptionsMenus.Host {

  /** Settings key: the pack shown last. */
  private static final String KEY_SHOWN = "mylevels_pack";
  private static final int REQUEST_IMPORT = 3001;
  private static final int COLS = 4;
  private static final int STAR_COLOR = 0xFFFFD34D;

  private SharedPreferences sp;
  private SoundManager      sound;
  private OptionsMenus      menus;

  private List<String>   ids;
  private UserPacks.Pack pack;
  private Map<Integer, HighscoreDO> best = new HashMap<Integer, HighscoreDO>();

  /** The screen's menu, hidden while a popup is open (less clutter). */
  private View         content;
  private TextView     packName;
  private TextView     packInfo;
  private LinearLayout tiles;

  @Override
  protected void attachBaseContext(Context base) {
    super.attachBaseContext(LocaleHelper.wrap(base));
  }

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    BackKey.handle(this, this::goHome);
    requestWindowFeature(Window.FEATURE_NO_TITLE);
    sp = Prefs.get(this);
    SystemUi.apply(this, sp.getBoolean(OptionsMenus.KEY_FULLSCREEN, true));
    sound = new SoundManager(this);
    sound.loadSound("stick", R.raw.stick);
    menus = new OptionsMenus(this, this);
    setContentView(buildLayout());
  }

  @Override
  protected void onResume() {
    super.onResume();
    sound.onResume();
    SystemUi.apply(this, sp.getBoolean(OptionsMenus.KEY_FULLSCREEN, true));
    load(sp.getString(KEY_SHOWN, null));   // back from the editor: reload
  }

  @Override
  protected void onPause() {
    super.onPause();
    sound.onPause();
  }

  @Override
  protected void onDestroy() {
    super.onDestroy();
    if (sound != null) {
      sound.cleanUp();
      sound = null;
    }
  }

  @Override
  public boolean onKeyDown(int keyCode, KeyEvent event) {
    if (BackKey.isLegacy(keyCode)) {
      goHome();
      return true;
    }
    return super.onKeyDown(keyCode, event);
  }

  private float dp(float v) {
    return v * getResources().getDisplayMetrics().density;
  }

  /*
   * Data.
   */

  /** Show a pack (the first if it's gone; a new one if there are none). */
  private void load(String id) {
    ids = UserPacks.ids(this);
    if (ids.isEmpty()) {
      try {
        UserPacks.create(this, getString(R.string.mylevels_default_name));
      } catch (IOException e) {
        // Shown as empty.
      }
      ids = UserPacks.ids(this);
    }
    if ((id == null) || !ids.contains(id)) {
      id = ids.isEmpty() ? null : ids.get(0);
    }
    pack = null;
    best.clear();
    if (id != null) {
      try {
        pack = UserPacks.load(this, id);
        sp.edit().putString(KEY_SHOWN, id).apply();
      } catch (IOException | RuntimeException e) {
        Toast.makeText(this, R.string.mylevels_cant_read, Toast.LENGTH_LONG).show();
      }
      best = loadBest(id);
    }
    render();
  }

  private Map<Integer, HighscoreDO> loadBest(String id) {
    Map<Integer, HighscoreDO> map = new HashMap<Integer, HighscoreDO>();
    HighscoreDB db = null;
    try {
      db = new HighscoreDB(this, LevelPacks.dbName(id));
      for (HighscoreDO hi : db.selectAll()) {
        HighscoreDO old = map.get(hi.getLevel());
        if ((old == null) || (hi.getShots() < old.getShots())) {
          map.put(hi.getLevel(), hi);
        }
      }
    } catch (RuntimeException e) {
      // None yet.
    } finally {
      if (db != null) db.close();
    }
    return map;
  }

  /*
   * Layout.
   */

  private View buildLayout() {
    FrameLayout root = new FrameLayout(this);
    ImageView art = new ImageView(this);
    art.setBackgroundColor(Color.BLACK);
    art.setScaleType(ImageView.ScaleType.CENTER_CROP);
    art.setImageResource(GameView.chooseArt(this, R.drawable.home_screen_hd,
                                            R.drawable.home_screen));
    root.addView(art, new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    View dim = new View(this);
    dim.setBackgroundColor(0x99081838);
    root.addView(dim, new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = (int) dp(12);
    col.setPadding(pad, pad, pad, pad);

    TextView title = new TextView(this);
    OptionsMenus.styleText(title, 24);
    title.setText(R.string.mylevels_title);
    col.addView(title);

    // ◀ pack ▶ (hold the name: rename, delete).
    LinearLayout packRow = new LinearLayout(this);
    packRow.setOrientation(LinearLayout.HORIZONTAL);
    packRow.setGravity(Gravity.CENTER);
    Button prev = MenuButtons.create(this, "◀", v -> { click(); step(-1); });
    Button next = MenuButtons.create(this, "▶", v -> { click(); step(1); });
    prev.setContentDescription(getString(R.string.mylevels_prev_pack));
    next.setContentDescription(getString(R.string.mylevels_next_pack));
    for (Button b : new Button[] { prev, next }) {
      b.setWidth((int) (b.getTextSize() * 3.5f));
    }
    LinearLayout middle = new LinearLayout(this);
    middle.setOrientation(LinearLayout.VERTICAL);
    middle.setGravity(Gravity.CENTER_HORIZONTAL);
    middle.setMinimumWidth((int) dp(170));
    packName = new TextView(this);
    OptionsMenus.styleText(packName, 19);
    packName.setSingleLine(true);
    packName.setEllipsize(android.text.TextUtils.TruncateAt.END);
    packName.setMaxWidth((int) dp(190));
    packInfo = new TextView(this);
    OptionsMenus.styleText(packInfo, 12);
    packInfo.setTypeface(null, Typeface.NORMAL);
    packInfo.setTextColor(0xFFC8E6FF);
    middle.addView(packName);
    middle.addView(packInfo);
    middle.setOnClickListener(v -> { click(); showPackMenu(); });
    middle.setOnLongClickListener(v -> { click(); showPackMenu(); return true; });
    packRow.addView(prev);
    packRow.addView(middle);
    packRow.addView(next);
    col.addView(packRow);

    tiles = new LinearLayout(this);
    tiles.setOrientation(LinearLayout.VERTICAL);
    tiles.setGravity(Gravity.CENTER_HORIZONTAL);
    tiles.setPadding(0, (int) dp(8), 0, (int) dp(4));
    col.addView(tiles);

    TextView hint = new TextView(this);
    OptionsMenus.styleText(hint, 12);
    hint.setTypeface(null, Typeface.NORMAL);
    hint.setTextColor(0xFFC8E6FF);
    hint.setText(R.string.mylevels_hint);
    hint.setPadding(0, 0, 0, (int) dp(8));
    col.addView(hint);

    col.addView(MenuButtons.grid(this, new Button[] {
        MenuButtons.create(this, R.string.mylevels_new_pack, v -> { click(); newPack(); }),
        MenuButtons.create(this, R.string.mylevels_share, v -> { click(); share(); }),
        MenuButtons.create(this, R.string.mylevels_import, v -> { click(); pickImport(); }),
        MenuButtons.create(this, R.string.mylevels_play_pack, v -> { click(); play(0); }) },
        MenuButtons.create(this, R.string.back, v -> { click(); goHome(); })));

    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    FrameLayout center = new FrameLayout(this);
    center.addView(col, new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
        Gravity.CENTER));
    scroll.addView(center);
    root.addView(scroll, new FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    content = scroll;
    return root;
  }

  private void render() {
    if (packName == null) {
      return;
    }
    tiles.removeAllViews();
    if (pack == null) {
      packName.setText("");
      packInfo.setText("");
      return;
    }
    packName.setText(pack.name);
    int n = pack.levels.size();
    int earned = 0, possible = 0;
    for (int i = 0; i < n; i++) {
      int par = pack.levels.get(i).rules.par;
      if (par > 0) {
        possible += 3;
        HighscoreDO b = best.get(i);
        if (b != null) earned += LevelPacks.stars(b.getShots(), par);
      }
    }
    String info = getResources().getQuantityString(R.plurals.mylevels_levels, n, n);
    if (possible > 0) {
      info += " · " + getString(R.string.level_select_pack_stars, earned, possible);
    }
    if (ids.size() > 1) {
      info += "  " + dots();
    }
    packInfo.setText(info);

    int cell = (int) dp(62);
    LinearLayout row = null;
    for (int i = 0; i <= n; i++) {
      if ((i % COLS) == 0) {
        row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_HORIZONTAL);
        tiles.addView(row);
      }
      LinearLayout tile = new LinearLayout(this);
      tile.setOrientation(LinearLayout.VERTICAL);
      tile.setGravity(Gravity.CENTER_HORIZONTAL);
      TextView bubble = new TextView(this);
      bubble.setGravity(Gravity.CENTER);
      bubble.setTypeface(null, Typeface.BOLD);
      bubble.setShadowLayer(4, 1, 1, Color.BLACK);
      bubble.setTextColor(Color.WHITE);
      TextView under = new TextView(this);
      under.setGravity(Gravity.CENTER);
      under.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
      under.setShadowLayer(3, 1, 1, Color.BLACK);
      if (i < n) {
        final int level = i;
        bubble.setText(Integer.toString(i + 1));
        bubble.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        bubble.setBackground(new LevelThumbDrawable(pack.levels.get(i).cells,
            getResources().getDisplayMetrics().density));
        HighscoreDO b = best.get(i);
        int stars = (b == null) ? 0 :
            LevelPacks.stars(b.getShots(), pack.levels.get(i).rules.par);
        under.setTextColor(STAR_COLOR);
        under.setText((stars > 0) ? starText(stars) : " ");
        bubble.setContentDescription(getString(R.string.mylevels_level_desc, i + 1));
        bubble.setOnClickListener(v -> { click(); edit(level); });
        bubble.setOnLongClickListener(v -> { click(); showLevelMenu(level); return true; });
      }
      else {
        bubble.setText("+");
        bubble.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 28);
        android.graphics.drawable.GradientDrawable ring =
            new android.graphics.drawable.GradientDrawable();
        ring.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        ring.setColor(0x800C285F);
        ring.setStroke((int) dp(2), 0xB3C8F4FF, dp(5), dp(4));
        bubble.setBackground(ring);
        under.setTextColor(Color.WHITE);
        under.setText(R.string.mylevels_new_level);
        bubble.setContentDescription(getString(R.string.mylevels_new_level));
        bubble.setOnClickListener(v -> { click(); edit(-1); });
      }
      tile.addView(bubble, new LinearLayout.LayoutParams(cell, cell));
      tile.addView(under, new LinearLayout.LayoutParams(
          cell + (int) dp(12), LinearLayout.LayoutParams.WRAP_CONTENT));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
          LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
      lp.setMargins((int) dp(4), (int) dp(4), (int) dp(4), (int) dp(4));
      row.addView(tile, lp);
    }
  }

  private String dots() {
    StringBuilder s = new StringBuilder();
    for (String id : ids) {
      if (s.length() > 0) s.append(' ');
      s.append(id.equals(pack.id) ? '●' : '○');
    }
    return s.toString();
  }

  private static String starText(int stars) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < 3; i++) {
      sb.append((i < stars) ? '★' : '☆');
    }
    return sb.toString();
  }

  private void step(int by) {
    if ((pack == null) || ids.size() < 2) {
      return;
    }
    int i = ids.indexOf(pack.id);
    load(ids.get((i + by + ids.size()) % ids.size()));
  }

  /*
   * Actions.
   */

  private void edit(int level) {
    if (pack == null) {
      return;
    }
    if ((level < 0) && (pack.levels.size() >= UserPacks.MAX_LEVELS)) {
      Toast.makeText(this, R.string.mylevels_full, Toast.LENGTH_LONG).show();
      return;
    }
    Intent intent = new Intent(this, LevelEditorActivity.class);
    intent.putExtra(LevelEditorActivity.EXTRA_PACK, pack.id);
    intent.putExtra(LevelEditorActivity.EXTRA_LEVEL, level);
    startActivity(intent);
  }

  /** Play the pack from a level, as Puzzle (it becomes the pack Puzzle plays). */
  private void play(int level) {
    if ((pack == null) || pack.levels.isEmpty()) {
      Toast.makeText(this, R.string.mylevels_no_levels, Toast.LENGTH_SHORT).show();
      return;
    }
    LevelPacks.setCurrent(this, pack.id);
    FrozenBubble.selectPuzzleLevel(this, level);
    Intent intent = new Intent(this, FrozenBubble.class);
    intent.putExtra("myPlayerId", (int) VirtualInput.PLAYER1);
    intent.putExtra("numPlayers", 1);
    intent.putExtra("opponentId", (int) FrozenBubble.HUMAN);
    intent.putExtra("gameLocale", (int) FrozenBubble.LOCALE_LOCAL);
    intent.putExtra("arcadeGame", false);
    intent.putExtra("playerSave", false);
    startActivity(intent);
    finish();
  }

  /** Hold a level: Play, Copy, Move Earlier / Later, Delete. */
  private void showLevelMenu(final int level) {
    final int n = pack.levels.size();
    menus.showPanel(null, R.string.mylevels_level_menu,
        item(R.string.mylevels_play, true, () -> play(level)),
        item(R.string.mylevels_edit, true, () -> edit(level)),
        item(R.string.mylevels_copy, n < UserPacks.MAX_LEVELS, () -> copy(level)),
        item(R.string.mylevels_move_earlier, level > 0, () -> move(level, -1)),
        item(R.string.mylevels_move_later, level < (n - 1), () -> move(level, 1)),
        item(R.string.mylevels_delete, true, () -> menus.confirm(
            R.string.mylevels_delete_title,
            getString(R.string.mylevels_delete_message, level + 1),
            R.string.mylevels_delete, () -> deleteLevel(level))));
  }

  /** Hold the pack's name: Rename, Delete Pack. */
  private void showPackMenu() {
    if (pack == null) {
      return;
    }
    menus.showPanel(null, R.string.mylevels_pack_menu,
        item(R.string.mylevels_rename, true, () -> menus.showTextEditor(
            R.string.mylevels_rename, pack.name, name -> {
              pack.name = name;
              saveAndShow(null, 0);
            })),
        item(R.string.mylevels_delete_pack, true, () -> menus.confirm(
            R.string.mylevels_delete_pack,
            getString(R.string.mylevels_delete_pack_message, pack.name),
            R.string.mylevels_delete, () -> {
              UserPacks.delete(this, pack.id);
              load(null);
            })));
  }

  /** A row that closes the panel, then runs. */
  private OptionsMenus.Item item(final int textId, final boolean enabled,
                                 final Runnable run) {
    return new OptionsMenus.Item() {
      public CharSequence label() {
        return getString(textId);
      }
      public boolean enabled() {
        return enabled;
      }
      public void onTap() {
        if (!enabled) return;
        menus.closeOpenMenu();
        run.run();
      }
    };
  }

  private void copy(int level) {
    int n = pack.levels.size();
    int[] map = new int[n];
    for (int k = 0; k < n; k++) {
      map[k] = (k <= level) ? k : k + 1;
    }
    pack.levels.add(level + 1, pack.levels.get(level).copy());
    saveAndShow(map, pack.levels.size());
  }

  private void move(int level, int by) {
    int other = level + by;
    int n = pack.levels.size();
    if ((other < 0) || (other >= n)) {
      return;
    }
    int[] map = new int[n];
    for (int k = 0; k < n; k++) {
      map[k] = k;
    }
    map[level] = other;
    map[other] = level;
    UserPacks.Level l = pack.levels.get(level);
    pack.levels.set(level, pack.levels.get(other));
    pack.levels.set(other, l);
    saveAndShow(map, n);
  }

  private void deleteLevel(int level) {
    int n = pack.levels.size();
    int[] map = new int[n];
    for (int k = 0; k < n; k++) {
      map[k] = (k < level) ? k : ((k == level) ? -1 : k - 1);
    }
    pack.levels.remove(level);
    saveAndShow(map, Math.max(1, n - 1));
  }

  private void saveAndShow(int[] map, int count) {
    try {
      UserPacks.save(this, pack);
      if (map != null) {
        UserPacks.remap(this, pack.id, map, count);
      }
    } catch (IOException e) {
      Toast.makeText(this, R.string.editor_save_failed, Toast.LENGTH_LONG).show();
    }
    load(pack.id);
  }

  private void newPack() {
    menus.showTextEditor(R.string.mylevels_new_pack,
        getString(R.string.mylevels_default_name), name -> {
          try {
            load(UserPacks.create(this, name));
          } catch (IOException e) {
            Toast.makeText(this, R.string.editor_save_failed, Toast.LENGTH_LONG).show();
          }
        });
  }

  /** Share Pack: the pack's file, to any app (email, chat, Drive...). */
  private void share() {
    if ((pack == null) || pack.levels.isEmpty()) {
      Toast.makeText(this, R.string.mylevels_no_levels, Toast.LENGTH_SHORT).show();
      return;
    }
    try {
      String safe = pack.name.replaceAll("[^A-Za-z0-9 _-]", "").trim();
      if (safe.isEmpty()) safe = "levels";
      File dir = ShareProvider.folder(this);
      File[] old = dir.listFiles();
      if (old != null) {
        for (File f : old) f.delete();
      }
      File f = new File(dir, safe + ".txt");
      try (OutputStream out = new FileOutputStream(f)) {
        out.write(UserPacks.toText(pack).getBytes(StandardCharsets.UTF_8));
      }
      Uri uri = ShareProvider.uriFor(this, f);
      Intent send = new Intent(Intent.ACTION_SEND);
      send.setType("text/plain");
      send.putExtra(Intent.EXTRA_STREAM, uri);
      send.putExtra(Intent.EXTRA_SUBJECT,
                    getString(R.string.mylevels_share_subject, pack.name));
      send.setClipData(android.content.ClipData.newRawUri(f.getName(), uri));
      send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      startActivity(Intent.createChooser(send, getString(R.string.mylevels_share)));
    } catch (IOException | ActivityNotFoundException e) {
      Toast.makeText(this, R.string.mylevels_share_failed, Toast.LENGTH_LONG).show();
    }
  }

  private void pickImport() {
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType("*/*");
    intent.putExtra(Intent.EXTRA_MIME_TYPES,
                    new String[] { "text/plain", "application/octet-stream" });
    try {
      startActivityForResult(intent, REQUEST_IMPORT);
    } catch (ActivityNotFoundException e) {
      Toast.makeText(this, R.string.opt_no_file_picker, Toast.LENGTH_LONG).show();
    }
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    if ((requestCode != REQUEST_IMPORT) || (resultCode != RESULT_OK) ||
        (data == null) || (data.getData() == null)) {
      return;
    }
    try (InputStream in = getContentResolver().openInputStream(data.getData())) {
      if (in == null) {
        throw new IOException("no stream");
      }
      java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      int got;
      while ((got = in.read(buf)) > 0) {
        bytes.write(buf, 0, got);
        if (bytes.size() > 512 * 1024) {
          throw new UserPacks.NotAPackException();
        }
      }
      String id = UserPacks.importPack(this, bytes.toByteArray(),
                                       getString(R.string.mylevels_imported_name));
      Toast.makeText(this, R.string.mylevels_imported, Toast.LENGTH_SHORT).show();
      sp.edit().putString(KEY_SHOWN, id).apply();
      load(id);
    } catch (UserPacks.NotAPackException e) {
      Toast.makeText(this, R.string.mylevels_not_a_pack, Toast.LENGTH_LONG).show();
    } catch (IOException | RuntimeException e) {
      Toast.makeText(this, R.string.mylevels_cant_read, Toast.LENGTH_LONG).show();
    }
  }

  private void goHome() {
    Intent intent = new Intent(this, HomeScreen.class);
    intent.putExtra("startHomeScreen", true);
    startActivity(intent);
    finish();
  }

  /*
   * OptionsMenus.Host
   */

  @Override
  public void click() {
    if (sound != null) {
      sound.playSound("stick", R.raw.stick);
    }
  }

  @Override
  public void onSettingChanged(String key) {
  }

  @Override
  public boolean pickMusicFolder() {
    return false;
  }

  /** A popup opens (New Pack, a menu, a question): only it shows. */
  @Override
  public void placePopup(Window window) {
    if (content != null) {
      content.setVisibility(View.INVISIBLE);
    }
  }

  /** Every popup is closed again: the menu comes back. */
  @Override
  public void onWindowFocusChanged(boolean hasFocus) {
    super.onWindowFocusChanged(hasFocus);
    if (hasFocus && (content != null)) {
      content.setVisibility(View.VISIBLE);
    }
  }
}
