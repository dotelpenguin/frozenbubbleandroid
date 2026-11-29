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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;

import org.jfedor.frozenbubble.FrozenBubble;
import org.jfedor.frozenbubble.LevelManager;
import org.jfedor.frozenbubble.R;
import org.jfedor.frozenbubble.SoundManager;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The level editor (My Levels › a level): paint bubbles onto the level's
 * grid, set its rules, test it on the real board, and save it into its
 * pack.  Layout "A" from the 1.5 mockups: the grid on top, then the
 * colours, then the tools.
 */
public class LevelEditorActivity extends Activity implements OptionsMenus.Host {

  public static final String EXTRA_PACK  = "pack";
  /** The level to edit (0-based); none or -1: a new level. */
  public static final String EXTRA_LEVEL = "level";

  private static final int ERASER    = -1;
  private static final int MAX_UNDO  = 60;
  private static final int BG        = 0xFF0C1E46;
  private static final int YELLOW    = 0xFFFFD34D;

  private static final int[] BUBBLE_HD = {
    R.drawable.bubble_1_hd, R.drawable.bubble_2_hd, R.drawable.bubble_3_hd,
    R.drawable.bubble_4_hd, R.drawable.bubble_5_hd, R.drawable.bubble_6_hd,
    R.drawable.bubble_7_hd, R.drawable.bubble_8_hd,
  };
  private static final int[] BUBBLE_BLIND_HD = {
    R.drawable.bubble_colourblind_1_hd, R.drawable.bubble_colourblind_2_hd,
    R.drawable.bubble_colourblind_3_hd, R.drawable.bubble_colourblind_4_hd,
    R.drawable.bubble_colourblind_5_hd, R.drawable.bubble_colourblind_6_hd,
    R.drawable.bubble_colourblind_7_hd, R.drawable.bubble_colourblind_8_hd,
  };

  private SharedPreferences sp;
  private SoundManager      sound;
  private OptionsMenus      menus;

  private UserPacks.Pack  pack;
  /** The level's number in its pack (-1 until a new level is saved). */
  private int             index;
  private UserPacks.Level level;
  /** As last saved (to know whether there are changes). */
  private UserPacks.Level saved;
  private final ArrayDeque<UserPacks.Level> undo = new ArrayDeque<UserPacks.Level>();

  private int     colour   = 0;
  private boolean mirror   = false;
  private boolean fillMode = false;
  /** Par "Auto": the fewest shots in this session's tests. */
  private boolean parAuto;
  /** Bubbles to ring in red (floating, when saving), or null. */
  private boolean[][] warn = null;

  private Bitmap[]    bubbles;
  private EditorGrid  grid;
  private TextView    titleView;
  private TextView    infoView;
  private View[]      swatches = new View[9];
  private Button      undoButton, mirrorButton, fillButton;

  @Override
  protected void attachBaseContext(Context base) {
    super.attachBaseContext(LocaleHelper.wrap(base));
  }

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    BackKey.handle(this, this::leave);
    requestWindowFeature(Window.FEATURE_NO_TITLE);
    sp = Prefs.get(this);
    SystemUi.apply(this, sp.getBoolean(OptionsMenus.KEY_FULLSCREEN, true));
    sound = new SoundManager(this);
    sound.loadSound("stick", R.raw.stick);
    menus = new OptionsMenus(this, this);

    try {
      pack = UserPacks.load(this, getIntent().getStringExtra(EXTRA_PACK));
    } catch (IOException | RuntimeException e) {
      Toast.makeText(this, R.string.mylevels_cant_read, Toast.LENGTH_LONG).show();
      finish();
      return;
    }
    index = getIntent().getIntExtra(EXTRA_LEVEL, -1);
    if ((index < 0) || (index >= pack.levels.size())) {
      index = -1;
      level = new UserPacks.Level();
    }
    else {
      level = pack.levels.get(index).copy();
    }
    saved   = level.copy();
    parAuto = (level.rules.par == 0);
    FrozenBubble.editorTestBest = 0;

    boolean blind = sp.getBoolean(OptionsMenus.KEY_COLORBLIND, false);
    bubbles = new Bitmap[8];
    for (int c = 0; c < 8; c++) {
      bubbles[c] = BitmapFactory.decodeResource(getResources(),
          (blind ? BUBBLE_BLIND_HD : BUBBLE_HD)[c]);
    }
    setContentView(buildLayout());
    refresh();
  }

  @Override
  protected void onResume() {
    super.onResume();
    sound.onResume();
    SystemUi.apply(this, sp.getBoolean(OptionsMenus.KEY_FULLSCREEN, true));
    // Back from a test: Auto par takes its fewest shots.
    if (parAuto && (level != null)) {
      level.rules.par = FrozenBubble.editorTestBest;
      refresh();
    }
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
      leave();
      return true;
    }
    return super.onKeyDown(keyCode, event);
  }

  /*
   * Layout.
   */

  private float dp(float v) {
    return v * getResources().getDisplayMetrics().density;
  }

  private View buildLayout() {
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(BG);

    // Top bar: Back, the pack and level, a summary, Rules.
    LinearLayout bar = new LinearLayout(this);
    bar.setOrientation(LinearLayout.HORIZONTAL);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                                           new int[] { 0xFF173A7A, 0xFF0C285F }));
    int p = (int) dp(4);
    bar.setPadding(p, p, p, p);
    Button back = smallButton("◀", v -> leave());
    back.setContentDescription(getString(R.string.back));
    bar.addView(back);
    LinearLayout words = new LinearLayout(this);
    words.setOrientation(LinearLayout.VERTICAL);
    titleView = new TextView(this);
    OptionsMenus.styleText(titleView, 18);
    titleView.setGravity(Gravity.START);
    titleView.setSingleLine(true);
    titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
    infoView = new TextView(this);
    OptionsMenus.styleText(infoView, 12);
    infoView.setGravity(Gravity.START);
    infoView.setTypeface(null, Typeface.NORMAL);
    infoView.setTextColor(0xFFC8E6FF);
    words.addView(titleView);
    words.addView(infoView);
    LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(0,
        LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    wlp.leftMargin = (int) dp(8);
    bar.addView(words, wlp);
    bar.addView(smallButton(getString(R.string.editor_rules), v -> showRules()));
    root.addView(bar);

    // The grid.
    grid = new EditorGrid(this);
    grid.setContentDescription(getString(R.string.editor_grid_desc));
    LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
    int m = (int) dp(8);
    glp.setMargins(m, m, m, m);
    root.addView(grid, glp);

    // The colours and the eraser.
    LinearLayout colours = new LinearLayout(this);
    colours.setOrientation(LinearLayout.HORIZONTAL);
    colours.setGravity(Gravity.CENTER);
    colours.setPadding(m, 0, m, 0);
    for (int c = 0; c <= 8; c++) {
      final int value = (c < 8) ? c : ERASER;
      View swatch;
      if (c < 8) {
        ImageView img = new ImageView(this);
        img.setImageBitmap(bubbles[c]);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        img.setContentDescription(getString(R.string.editor_colour, c + 1));
        swatch = img;
      }
      else {
        TextView erase = new TextView(this);
        erase.setText("✕");
        erase.setGravity(Gravity.CENTER);
        erase.setTextColor(Color.WHITE);
        erase.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        erase.setTypeface(null, Typeface.BOLD);
        erase.setContentDescription(getString(R.string.editor_eraser));
        swatch = erase;
      }
      int pad = (int) dp(4);
      swatch.setPadding(pad, pad, pad, pad);
      swatch.setOnClickListener(v -> {
        click();
        colour = value;
        if (fillMode && (value == ERASER)) {
          fillMode = false;
        }
        refresh();
      });
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, (int) dp(44), 1f);
      slp.setMargins((int) dp(1), 0, (int) dp(1), 0);
      colours.addView(swatch, slp);
      swatches[c] = swatch;
    }
    root.addView(colours);

    // The tools.
    LinearLayout tools = new LinearLayout(this);
    tools.setOrientation(LinearLayout.HORIZONTAL);
    tools.setGravity(Gravity.CENTER);
    tools.setPadding(m, m, m, 0);
    undoButton   = toolButton(R.string.editor_undo,   v -> undo());
    mirrorButton = toolButton(R.string.editor_mirror, v -> {
      mirror = !mirror;
      refresh();
    });
    fillButton   = toolButton(R.string.editor_fill,   v -> {
      fillMode = !fillMode;
      if (fillMode && (colour == ERASER)) {
        colour = 0;
      }
      refresh();
    });
    Button test = toolButton(R.string.editor_test, v -> test());
    Button save = toolButton(R.string.editor_save, v -> save());
    for (Button b : new Button[] { undoButton, mirrorButton, fillButton, test, save }) {
      LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0,
          LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
      blp.setMargins((int) dp(2), 0, (int) dp(2), 0);
      tools.addView(b, blp);
    }
    root.addView(tools);

    TextView hint = new TextView(this);
    OptionsMenus.styleText(hint, 11);
    hint.setTypeface(null, Typeface.NORMAL);
    hint.setTextColor(0xFFC8E6FF);
    hint.setText(R.string.editor_hint);
    hint.setPadding(m, (int) dp(4), m, m);
    root.addView(hint);

    FrameLayout frame = new FrameLayout(this);
    frame.addView(root);
    return frame;
  }

  private Button smallButton(CharSequence text, View.OnClickListener l) {
    Button b = MenuButtons.create(this, text, v -> {
      click();
      l.onClick(v);
    });
    b.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
    b.setMinWidth((int) dp(48));
    b.setMinimumWidth((int) dp(48));
    return b;
  }

  private Button toolButton(int textId, View.OnClickListener l) {
    Button b = MenuButtons.create(this, textId, v -> {
      click();
      l.onClick(v);
    });
    b.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
    b.setSingleLine(true);
    b.setPadding(0, b.getPaddingTop(), 0, b.getPaddingBottom());
    return b;
  }

  /** Titles, summary, tool states and the grid. */
  private void refresh() {
    if (titleView == null) {
      return;
    }
    int number = (index >= 0) ? index + 1 : pack.levels.size() + 1;
    titleView.setText(getString(R.string.editor_title, pack.name, number));
    int count   = level.count();
    int colours = Integer.bitCount(level.colours());
    StringBuilder info = new StringBuilder(getResources().getQuantityString(
        R.plurals.editor_bubbles, count, count));
    info.append(" · ").append(getResources().getQuantityString(
        R.plurals.editor_colours, colours, colours));
    if (!level.rules.drop) {
      info.append(" · ").append(getString(R.string.editor_no_drop_short));
    }
    if (level.rules.shots > 0) {
      info.append(" · ").append(getString(R.string.editor_shots_short,
                                                level.rules.shots));
    }
    if (level.rules.par > 0) {
      info.append(" · ").append(getString(R.string.editor_par_short,
                                                level.rules.par));
    }
    infoView.setText(info);
    for (int c = 0; c <= 8; c++) {
      int value = (c < 8) ? c : ERASER;
      GradientDrawable ring = new GradientDrawable();
      ring.setShape(GradientDrawable.OVAL);
      if (value == colour) {
        ring.setStroke((int) dp(3), YELLOW);
        ring.setColor(0x33FFD34D);
      }
      else {
        ring.setColor((c == 8) ? 0xFF0C285F : Color.TRANSPARENT);
        if (c == 8) ring.setStroke((int) dp(2), 0x99C8F4FF);
      }
      swatches[c].setBackground(ring);
      swatches[c].setSelected(value == colour);
    }
    mirrorButton.setText(mark(R.string.editor_mirror, mirror));
    fillButton.setText(mark(R.string.editor_fill, fillMode));
    undoButton.setEnabled(!undo.isEmpty());
    undoButton.setAlpha(undo.isEmpty() ? 0.45f : 1f);
    grid.invalidate();
  }

  private String mark(int textId, boolean on) {
    return (on ? "✓ " : "") + getString(textId);
  }

  /*
   * Editing.
   */

  private void pushUndo() {
    undo.push(level.copy());
    while (undo.size() > MAX_UNDO) {
      undo.removeLast();
    }
  }

  private void undo() {
    if (!undo.isEmpty()) {
      level = undo.pop();
      warn  = null;
      refresh();
    }
  }

  /** The cell across the centre line (for Mirror). */
  private static int mirrorColumn(int i, int j) {
    return ((j % 2) == 0) ? (LevelManager.NUM_COLS - 1 - i)
                          : (LevelManager.NUM_COLS - i);
  }

  private boolean paint(int i, int j) {
    boolean changed = set(i, j, colour);
    if (mirror) {
      changed |= set(mirrorColumn(i, j), j, colour);
    }
    return changed;
  }

  private boolean set(int i, int j, int value) {
    if (!UserPacks.Level.exists(i, j) || (j < 0) || (j >= UserPacks.ROWS) ||
        (level.cells[i][j] == value)) {
      return false;
    }
    level.cells[i][j] = (byte) value;
    return true;
  }

  /** Fill: the touching cells of the same colour (or empty) take the colour. */
  private void fill(int i, int j) {
    floodFill(i, j);
    if (mirror) {
      floodFill(mirrorColumn(i, j), j);
    }
  }

  private void floodFill(int i, int j) {
    if (!UserPacks.Level.exists(i, j)) {
      return;
    }
    byte target = level.cells[i][j];
    if (target == colour) {
      return;
    }
    ArrayDeque<int[]> todo = new ArrayDeque<int[]>();
    todo.add(new int[] { i, j });
    level.cells[i][j] = (byte) colour;
    while (!todo.isEmpty()) {
      int[] c = todo.poll();
      for (int[] n : UserPacks.Level.neighbours(c[0], c[1])) {
        int x = n[0], y = n[1];
        if ((y >= 0) && (y < UserPacks.ROWS) && UserPacks.Level.exists(x, y) &&
            (level.cells[x][y] == target)) {
          level.cells[x][y] = (byte) colour;
          todo.add(n);
        }
      }
    }
  }

  /*
   * Rules, test, save, leave.
   */

  private void showRules() {
    menus.showPanel(null, R.string.editor_rules,
      new OptionsMenus.Item() {
        public CharSequence label() {
          return OptionsMenus.rowLabel(getString(R.string.editor_drop), null,
                                       getString(R.string.editor_drop_note));
        }
        public Boolean checked() {
          return level.rules.drop;
        }
        public void onTap() {
          level.rules.drop = !level.rules.drop;
          refresh();
        }
      },
      new OptionsMenus.Item() {
        public CharSequence label() {
          return OptionsMenus.rowLabel(getString(R.string.editor_max_shots),
              (level.rules.shots > 0) ? Integer.toString(level.rules.shots)
                                      : getString(R.string.editor_off),
              getString(R.string.editor_max_shots_note));
        }
        public void onTap() {
          menus.showNumberPicker(R.string.editor_max_shots, level.rules.shots,
              99, R.string.editor_off, n -> {
                level.rules.shots = n;
                refresh();
              });
        }
      },
      new OptionsMenus.Item() {
        public CharSequence label() {
          String value;
          if (parAuto) {
            value = (level.rules.par > 0) ?
                getString(R.string.editor_auto_value, level.rules.par) :
                getString(R.string.editor_auto);
          }
          else {
            value = Integer.toString(level.rules.par);
          }
          return OptionsMenus.rowLabel(getString(R.string.editor_par), value,
                                       getString(R.string.editor_par_note));
        }
        public void onTap() {
          menus.showNumberPicker(R.string.editor_par,
              parAuto ? 0 : level.rules.par, 99, R.string.editor_auto, n -> {
                parAuto = (n == 0);
                level.rules.par = parAuto ? FrozenBubble.editorTestBest : n;
                refresh();
              });
        }
      });
  }

  /** Play the level on the real board (no scores); back here after. */
  private void test() {
    if (level.count() == 0) {
      Toast.makeText(this, R.string.editor_empty, Toast.LENGTH_SHORT).show();
      return;
    }
    UserPacks.Pack one = new UserPacks.Pack("test", pack.name);
    UserPacks.Level copy = level.copy();
    copy.rules.par = 0;
    one.levels.add(copy);
    byte[] data = UserPacks.toText(one).getBytes(StandardCharsets.UTF_8);
    Intent intent = new Intent(this, FrozenBubble.class);
    intent.setAction(FrozenBubble.EDITORACTION);
    intent.putExtra("levels", data);
    intent.putExtra("startingLevel", 0);
    intent.putExtra(FrozenBubble.EXTRA_EDITOR_TEST, true);
    startActivity(intent);
  }

  /** Check, then save the level into its pack (and stay here). */
  private void save() {
    save(null);
  }

  private void save(Runnable after) {
    if (level.count() == 0) {
      Toast.makeText(this, R.string.editor_empty, Toast.LENGTH_SHORT).show();
      return;
    }
    final boolean[][] floating = level.floating();
    int loose = 0;
    for (boolean[] column : floating) {
      for (boolean f : column) {
        if (f) loose++;
      }
    }
    if (loose > 0) {
      warn = floating;
      grid.invalidate();
      menus.confirm(R.string.editor_cant_save,
          getResources().getQuantityString(R.plurals.editor_floating, loose, loose),
          R.string.editor_remove_them, () -> {
            pushUndo();
            for (int i = 0; i < floating.length; i++) {
              for (int j = 0; j < floating[i].length; j++) {
                if (floating[i][j]) level.cells[i][j] = -1;
              }
            }
            warn = null;
            refresh();
          });
      return;
    }
    try {
      UserPacks.Pack p = UserPacks.load(this, pack.id);
      int before = p.levels.size();
      int[] map = new int[before];
      for (int k = 0; k < before; k++) {
        map[k] = k;
      }
      UserPacks.Level copy = level.copy();
      if (parAuto) {
        copy.rules.par = FrozenBubble.editorTestBest;
      }
      if ((index >= 0) && (index < before)) {
        p.levels.set(index, copy);
        map[index] = -1;   // changed: its old best scores no longer fit
      }
      else {
        if (before >= UserPacks.MAX_LEVELS) {
          Toast.makeText(this, R.string.mylevels_full, Toast.LENGTH_LONG).show();
          return;
        }
        p.levels.add(copy);
        index = before;
      }
      UserPacks.save(this, p);
      UserPacks.remap(this, p.id, map, p.levels.size());
      pack  = p;
      level = copy.copy();
      saved = copy.copy();
      Toast.makeText(this, R.string.editor_saved, Toast.LENGTH_SHORT).show();
      refresh();
      if (after != null) {
        after.run();
      }
    } catch (IOException | RuntimeException e) {
      Toast.makeText(this, R.string.editor_save_failed, Toast.LENGTH_LONG).show();
    }
  }

  /** Back: ask first if there are changes not saved. */
  private void leave() {
    if ((level == null) || level.sameAs(saved)) {
      finish();
      return;
    }
    menus.confirm(R.string.editor_leave_title,
                  getString(R.string.editor_leave_message),
                  R.string.editor_discard, this::finish);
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

  @Override
  public void placePopup(Window window) {
  }

  /*
   * The grid.
   */

  private final class EditorGrid extends View {
    private final Paint  paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint  dash  = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint  line  = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF  r     = new RectF();
    private float size, x0, y0, step;
    private int   lastI = -1, lastJ = -1;
    private boolean stroke = false;

    EditorGrid(Context context) {
      super(context);
      dash.setStyle(Paint.Style.STROKE);
      dash.setColor(0x59C8F4FF);
      dash.setStrokeWidth(dp(1.5f));
      dash.setPathEffect(new DashPathEffect(new float[] { dp(3), dp(3) }, 0));
      line.setStyle(Paint.Style.STROKE);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
      float pad = dp(10);
      float byW = (w - (2 * pad)) / LevelManager.NUM_COLS;
      float byH = (h - (2 * pad)) / (1 + ((UserPacks.ROWS - 1) * 0.875f));
      size = Math.max(1, Math.min(byW, byH));
      step = size * 0.875f;
      x0   = (w - (LevelManager.NUM_COLS * size)) / 2;
      y0   = (h - (size + ((UserPacks.ROWS - 1) * step))) / 2;
    }

    private float cx(int i, int j) {
      return x0 + (i * size) + (size / 2) - (((j % 2) == 1) ? size / 2 : 0);
    }

    private float cy(int j) {
      return y0 + (j * step) + (size / 2);
    }

    @Override
    protected void onDraw(Canvas c) {
      // The board: an icy panel.
      float m = dp(4);
      r.set(x0 - m, y0 - m, x0 + (LevelManager.NUM_COLS * size) + m,
            y0 + size + ((UserPacks.ROWS - 1) * step) + m);
      paint.setStyle(Paint.Style.FILL);
      paint.setShader(new LinearGradient(0, r.top, 0, r.bottom,
          0xFF5D6FA8, 0xFF2D3C6E, Shader.TileMode.CLAMP));
      c.drawRoundRect(r, dp(14), dp(14), paint);
      paint.setShader(null);
      line.setColor(0x73C8F4FF);
      line.setStrokeWidth(dp(2));
      line.setPathEffect(null);
      c.drawRoundRect(r, dp(14), dp(14), line);
      // Mirror: the centre line.
      if (mirror) {
        line.setColor(0x8CFFD34D);
        line.setStrokeWidth(dp(1.5f));
        line.setPathEffect(new DashPathEffect(new float[] { dp(6), dp(4) }, 0));
        float mid = x0 + ((LevelManager.NUM_COLS * size) / 2);
        c.drawLine(mid, r.top, mid, r.bottom, line);
      }
      for (int j = 0; j < UserPacks.ROWS; j++) {
        for (int i = j % 2; i < LevelManager.NUM_COLS; i++) {
          float x = cx(i, j), y = cy(j), h = size / 2;
          int b = level.cells[i][j];
          if (b >= 0) {
            r.set(x - h, y - h, x + h, y + h);
            c.drawBitmap(bubbles[b], null, r, paint);
          }
          else {
            c.drawCircle(x, y, h * 0.76f, dash);
          }
          if ((warn != null) && warn[i][j]) {
            line.setColor(0xFFE8524A);
            line.setStrokeWidth(dp(3));
            line.setPathEffect(null);
            c.drawCircle(x, y, h + dp(1), line);
          }
        }
      }
    }

    /** The cell under a point, or null. */
    private int[] cellAt(float x, float y) {
      int best = -1, bi = 0, bj = 0;
      float bestD = Float.MAX_VALUE;
      int jGuess = Math.round((y - y0 - (size / 2)) / step);
      for (int j = jGuess - 1; j <= jGuess + 1; j++) {
        if ((j < 0) || (j >= UserPacks.ROWS)) continue;
        for (int i = j % 2; i < LevelManager.NUM_COLS; i++) {
          float dx = cx(i, j) - x, dy = cy(j) - y;
          float d = (dx * dx) + (dy * dy);
          if (d < bestD) {
            bestD = d;
            best  = 1;
            bi = i;
            bj = j;
          }
        }
      }
      float limit = size * 0.62f;
      return ((best > 0) && (bestD <= limit * limit)) ? new int[] { bi, bj } : null;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
      int[] cell = cellAt(e.getX(), e.getY());
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          warn   = null;
          stroke = false;
          lastI  = lastJ = -1;
          if (cell != null) {
            pushUndo();
            stroke = true;
            if (fillMode) {
              fill(cell[0], cell[1]);
            }
            else {
              paint(cell[0], cell[1]);
            }
            lastI = cell[0];
            lastJ = cell[1];
            refresh();
          }
          return true;
        case MotionEvent.ACTION_MOVE:
          if (stroke && !fillMode && (cell != null) &&
              ((cell[0] != lastI) || (cell[1] != lastJ))) {
            lastI = cell[0];
            lastJ = cell[1];
            if (paint(cell[0], cell[1])) {
              refresh();
            }
          }
          return true;
        case MotionEvent.ACTION_UP:
        case MotionEvent.ACTION_CANCEL:
          if (stroke && !undo.isEmpty() && level.sameAs(undo.peek())) {
            undo.pop();   // the stroke changed nothing
          }
          stroke = false;
          refresh();
          performClick();
          return true;
        default:
          return true;
      }
    }

    @Override
    public boolean performClick() {
      return super.performClick();
    }
  }
}
