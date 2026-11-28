/*
 *                 [[ Frozen-Bubble ]]
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * version 2 or 3, as published by the Free Software Foundation.
 */

package com.efortin.frozenbubble;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jfedor.frozenbubble.FrozenBubble;
import org.jfedor.frozenbubble.GameView;
import org.jfedor.frozenbubble.LevelManager;
import org.jfedor.frozenbubble.R;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Puzzle level select: a paged grid of level bubbles, 15 to a page,
 * each with its stars (1 to 3, against the level's par) and best score
 * (fewest shots) under it, and the pack's star total by its name.
 * <ul>
 * <li>Unlocked levels show a preview; tapping one plays it (replacing a
 *     saved Puzzle game).
 * <li>The highest level reached is marked in yellow (and enlarged).
 * <li>Levels not reached yet are frozen and can't be played.
 * </ul>
 * <p>Cheat mode: tapping a frozen level {@value #CHEAT_TAPS} times in a
 * row unlocks every level.  Tapping the title {@value #CHEAT_TAPS} times
 * locks them again (as does Reset Level Progress).  Levels played
 * meanwhile stay unlocked.
 */
public class LevelSelect {

  /** What the home screen provides. */
  public interface Host {
    void click();
    /** Show a popup over the dimmed menu. */
    void showPopup(AlertDialog dialog);
    /** Play the chosen level (0-based). */
    void play(int level);
    /** Back: return to the previous menu. */
    void back();
  }

  private static final int COLS     = 5;
  private static final int ROWS     = 3;
  private static final int PER_PAGE = COLS * ROWS;

  /** Settings key: all levels unlocked. */
  public static final String KEY_CHEAT = "cheat_all_levels";
  private static final int  CHEAT_TAPS = 7;
  /** Taps further apart than this start counting again. */
  private static final long CHEAT_TAP_GAP_MS = 1500;

  private static final int[] BUBBLE_HD = {
    R.drawable.bubble_1_hd, R.drawable.bubble_2_hd, R.drawable.bubble_3_hd,
    R.drawable.bubble_4_hd, R.drawable.bubble_5_hd, R.drawable.bubble_6_hd,
    R.drawable.bubble_7_hd, R.drawable.bubble_8_hd,
  };
  private static final int[] BUBBLE = {
    R.drawable.bubble_1, R.drawable.bubble_2, R.drawable.bubble_3,
    R.drawable.bubble_4, R.drawable.bubble_5, R.drawable.bubble_6,
    R.drawable.bubble_7, R.drawable.bubble_8,
  };
  private static final int[] FROZEN_HD = {
    R.drawable.frozen_1_hd, R.drawable.frozen_2_hd, R.drawable.frozen_3_hd,
    R.drawable.frozen_4_hd, R.drawable.frozen_5_hd, R.drawable.frozen_6_hd,
    R.drawable.frozen_7_hd, R.drawable.frozen_8_hd,
  };
  private static final int[] FROZEN = {
    R.drawable.frozen_1, R.drawable.frozen_2, R.drawable.frozen_3,
    R.drawable.frozen_4, R.drawable.frozen_5, R.drawable.frozen_6,
    R.drawable.frozen_7, R.drawable.frozen_8,
  };

  private final Activity activity;
  private final Host     host;
  /** The level packs, and the one shown (see LevelPacks). */
  private final List<String> packs;
  private String           pack;
  private int              numLevels;
  private int              reached;   // highest level reached (0-based)
  private int              highest;   // highest level that can be chosen
  /** Best score of each completed level (0-based level → score). */
  private Map<Integer, HighscoreDO> best;
  /** The pack's levels, for the previews in the level bubbles. */
  private LevelManager levels;
  private TextView packLabel;
  private TextView packDots;
  private TextView packStars;
  /** Each level's par (shots for 3 stars; 0: none), see LevelPacks. */
  private int[] pars = new int[0];

  private int page;
  private int selected;

  private final TextView[] cells = new TextView[PER_PAGE];
  /** The best score under each level bubble ("14 shots"). */
  private final TextView[] cellScores = new TextView[PER_PAGE];
  private TextView pageLabel;
  private Button   prev, next;
  private AlertDialog dialog;
  private TextView    titleView;
  /** Taps on frozen levels, for cheat mode. */
  private int  lockedTaps    = 0;
  private long lastLockedTap = 0;

  /**
   * The current level's mark: a gold ring on its bubble's edge with a
   * soft gold glow just outside it (drawn past the bubble's bounds; the
   * rows don't clip it).
   */
  private static final class CurrentRing extends android.graphics.drawable.Drawable {
    private final android.graphics.Paint ring =
        new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Paint glow =
        new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    private final float dp;

    CurrentRing(float dp) {
      this.dp = dp;
      ring.setStyle(android.graphics.Paint.Style.STROKE);
      ring.setStrokeWidth(3 * dp);
      ring.setColor(STAR_COLOR);
    }

    @Override
    public void draw(android.graphics.Canvas canvas) {
      android.graphics.Rect b = getBounds();
      float cx = b.exactCenterX(), cy = b.exactCenterY();
      float r  = Math.min(b.width(), b.height()) / 2f;
      float outer = r + (7 * dp);
      glow.setShader(new android.graphics.RadialGradient(cx, cy, outer,
          new int[] { 0x00FFD34D, 0x00FFD34D, 0xB0FFD34D, 0x00FFD34D },
          new float[] { 0f, (r - (2 * dp)) / outer, r / outer, 1f },
          android.graphics.Shader.TileMode.CLAMP));
      canvas.drawCircle(cx, cy, outer, glow);
      canvas.drawCircle(cx, cy, r - (1.5f * dp), ring);
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(android.graphics.ColorFilter cf) { }
    @Override
    @SuppressWarnings("deprecation")
    public int getOpacity() {
      return android.graphics.PixelFormat.TRANSLUCENT;
    }
  }

  /** Gold, for the stars. */
  private static final int STAR_COLOR = 0xFFFFD34D;

  private int parOf(int level) {
    return ((level >= 0) && (level < pars.length)) ? pars[level] : 0;
  }

  /** "★★☆" for 2 stars. */
  private static String starText(int stars) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < 3; i++) {
      sb.append((i < stars) ? '\u2605' : '\u2606');
    }
    return sb.toString();
  }

  /** The pack's stars: { earned, possible } (levels with a par only). */
  private int[] packStarTotal() {
    int earned = 0, possible = 0;
    for (int level = 0; level < numLevels; level++) {
      int par = parOf(level);
      if (par <= 0) {
        continue;
      }
      possible += 3;
      HighscoreDO b = best.get(level);
      if (b != null) {
        earned += LevelPacks.stars(b.getShots(), par);
      }
    }
    return new int[] { earned, possible };
  }

  public LevelSelect(Activity activity, Host host) {
    this.activity  = activity;
    this.host      = host;
    this.packs     = LevelPacks.ids(activity);
    loadPack(LevelPacks.current(activity));
  }

  /** Show a pack: its levels, progress and best scores. */
  private void loadPack(String id) {
    pack      = id;
    levels    = LevelPacks.levels(activity, id);
    numLevels = (levels != null) ? Math.max(1, levels.getNumLevels()) : 1;
    best      = loadBestScores(activity, id);
    pars      = LevelPacks.pars(activity, id);
    int bestCompleted = -1;
    for (int level : best.keySet()) {
      bestCompleted = Math.max(bestCompleted, level);
    }
    reached  = Math.min(numLevels - 1,
        FrozenBubble.getHighestPuzzleLevel(activity, id, bestCompleted));
    highest  = cheatOn(activity) ? numLevels - 1 : reached;
    selected = Math.max(0, Math.min(highest,
                                    FrozenBubble.getPuzzleLevel(activity, id)));
    page     = selected / PER_PAGE;
  }

  private void switchPack(int step) {
    int i = packs.indexOf(pack);
    i = (i + step + packs.size()) % packs.size();
    loadPack(packs.get(i));
    render();
  }

  public static boolean cheatOn(android.content.Context context) {
    return Prefs.get(context).getBoolean(KEY_CHEAT, false);
  }

  public static void setCheat(android.content.Context context, boolean on) {
    Prefs.get(context)
        .edit().putBoolean(KEY_CHEAT, on).apply();
  }

  /** The best (fewest shots, then fastest) score of each level. */
  private static Map<Integer, HighscoreDO> loadBestScores(Activity activity,
                                                         String pack) {
    Map<Integer, HighscoreDO> map = new HashMap<Integer, HighscoreDO>();
    HighscoreDB db = null;
    try {
      db = new HighscoreDB(activity, LevelPacks.dbName(pack));
      List<HighscoreDO> all = db.selectAll();
      for (HighscoreDO hi : all) {
        HighscoreDO old = map.get(hi.getLevel());
        if ((old == null) || (hi.getShots() < old.getShots()) ||
            ((hi.getShots() == old.getShots()) &&
             (hi.getTime() < old.getTime()))) {
          map.put(hi.getLevel(), hi);
        }
      }
    } catch (RuntimeException e) {
      // No scores yet, or the database can't be read: show none.
    } finally {
      if (db != null) {
        db.close();
      }
    }
    return map;
  }

  public void show() {
    dialog = new AlertDialog.Builder(activity).create();
    final float dp = activity.getResources().getDisplayMetrics().density;

    LinearLayout box = new LinearLayout(activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setClipChildren(false);   // the current level's glow
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = (int) (8 * dp);
    box.setPadding(pad, pad, pad, pad);

    final TextView title = new TextView(activity);
    OptionsMenus.styleText(title, 22);
    setTitle(title);
    titleView = title;
    // Cheat mode off: tap the title several times.  (It is turned on by
    // tapping a frozen level several times: see choose().)
    final int[]  taps    = { 0 };
    final long[] lastTap = { 0 };
    title.setOnClickListener(v -> {
      long now = android.os.SystemClock.uptimeMillis();
      taps[0] = (now - lastTap[0] < CHEAT_TAP_GAP_MS) ? taps[0] + 1 : 1;
      lastTap[0] = now;
      if ((taps[0] >= CHEAT_TAPS) && cheatOn(activity)) {
        taps[0] = 0;
        toggleCheat(title);
      }
    });
    box.addView(title);

    // The level pack: ◀ Original ▶ (only with more than one pack).
    if (packs.size() > 1) {
      LinearLayout packRow = new LinearLayout(activity);
      packRow.setOrientation(LinearLayout.HORIZONTAL);
      packRow.setGravity(Gravity.CENTER);
      Button packPrev = MenuButtons.create(activity, "◀", v -> {
        host.click();
        switchPack(-1);
      });
      Button packNext = MenuButtons.create(activity, "▶", v -> {
        host.click();
        switchPack(1);
      });
      for (Button b : new Button[] { packPrev, packNext }) {
        b.setWidth((int) (b.getTextSize() * 3.5f));
      }
      // "Level Pack" over the pack's name, and a dot for each pack (the
      // shown one filled), so it is clear the arrows change the pack.
      // Tapping the name changes it too.
      TextView caption = new TextView(activity);
      OptionsMenus.styleText(caption, 13);
      caption.setTypeface(null, Typeface.NORMAL);
      caption.setText(R.string.pack_caption);
      packLabel = new TextView(activity);
      OptionsMenus.styleText(packLabel, 20);
      packDots = new TextView(activity);
      OptionsMenus.styleText(packDots, 11);
      packStars = new TextView(activity);
      OptionsMenus.styleText(packStars, 14);
      packStars.setTextColor(STAR_COLOR);
      LinearLayout middle = new LinearLayout(activity);
      middle.setOrientation(LinearLayout.VERTICAL);
      middle.setGravity(Gravity.CENTER_HORIZONTAL);
      middle.setMinimumWidth((int) (160 * dp));
      middle.addView(caption);
      middle.addView(packLabel);
      middle.addView(packDots);
      middle.addView(packStars);
      middle.setOnClickListener(v -> {
        host.click();
        switchPack(1);
      });
      packRow.addView(packPrev);
      packRow.addView(middle);
      packRow.addView(packNext);
      box.addView(packRow);
    }

    // The grid of level bubbles.
    int cell = (int) (54 * dp);
    int gap  = (int) (5 * dp);
    for (int r = 0; r < ROWS; r++) {
      LinearLayout row = new LinearLayout(activity);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(Gravity.CENTER_HORIZONTAL);
      row.setClipChildren(false);   // the current level's glow
      for (int c = 0; c < COLS; c++) {
        final int index = (r * COLS) + c;
        TextView t = new TextView(activity);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        t.setTypeface(null, Typeface.BOLD);
        t.setShadowLayer(4, 1, 1, Color.BLACK);
        t.setOnClickListener(v -> choose((page * PER_PAGE) + index));
        TextView score = new TextView(activity);
        score.setGravity(Gravity.CENTER);
        score.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
        score.setTextColor(0xFFDDEEFF);
        score.setShadowLayer(3, 1, 1, Color.BLACK);
        score.setMaxLines(2);
        score.setLineSpacing(0, 0.9f);
        score.setOnClickListener(v -> choose((page * PER_PAGE) + index));
        // The bubble, with its best score under it.
        LinearLayout column = new LinearLayout(activity);
        column.setClipChildren(false);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        column.addView(t, new LinearLayout.LayoutParams(cell, cell));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
            cell + (2 * gap), LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = (int) (2 * dp);
        column.addView(score, slp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(gap, gap, gap, gap);
        row.addView(column, lp);
        cells[index] = t;
        cellScores[index] = score;
      }
      box.addView(row);
    }

    // Page arrows.
    LinearLayout nav = new LinearLayout(activity);
    nav.setOrientation(LinearLayout.HORIZONTAL);
    nav.setGravity(Gravity.CENTER);
    prev = MenuButtons.create(activity, "◀", v -> {
      host.click();
      setPage(page - 1);
    });
    next = MenuButtons.create(activity, "▶", v -> {
      host.click();
      setPage(page + 1);
    });
    for (Button b : new Button[] { prev, next }) {
      b.setWidth((int) (b.getTextSize() * 3.5f));
    }
    pageLabel = new TextView(activity);
    OptionsMenus.styleText(pageLabel, 16);
    pageLabel.setMinWidth((int) (110 * dp));
    nav.addView(prev);
    nav.addView(pageLabel);
    nav.addView(next);
    box.addView(nav);


    Button back = MenuButtons.create(activity, R.string.back, v -> {
      host.click();
      dialog.dismiss();
      host.back();
    });
    OptionsMenus.widen(back);
    box.addView(MenuButtons.column(activity, back));

    ScrollView scroll = new ScrollView(activity);
    scroll.addView(box);
    dialog.setView(scroll);
    dialog.setOnCancelListener(d -> host.back());
    render();
    host.showPopup(dialog);
  }

  private void setTitle(TextView title) {
    title.setText(cheatOn(activity) ? R.string.level_select_title_cheat
                                    : R.string.level_select_title);
  }

  private void toggleCheat(TextView title) {
    boolean on = !cheatOn(activity);
    setCheat(activity, on);
    host.click();
    highest = on ? numLevels - 1 : reached;
    if (selected > highest) {
      selected = highest;
      page = selected / PER_PAGE;
    }
    setTitle(title);
    render();
    Toast.makeText(activity, on ? R.string.cheat_on : R.string.cheat_off,
                   Toast.LENGTH_SHORT).show();
  }

  /** A level bubble was tapped: play it, or count taps on frozen ones. */
  private void choose(int level) {
    if (level >= numLevels) {
      return;
    }
    if (level <= highest) {
      host.click();
      dialog.dismiss();
      // Playing a level makes its pack the one Puzzle plays.
      LevelPacks.setCurrent(activity, pack);
      host.play(level);
      return;
    }
    // A frozen level: tapped several times in a row, cheat mode unlocks
    // every level.
    long now = android.os.SystemClock.uptimeMillis();
    lockedTaps = (now - lastLockedTap < CHEAT_TAP_GAP_MS) ? lockedTaps + 1 : 1;
    lastLockedTap = now;
    if ((lockedTaps >= CHEAT_TAPS) && !cheatOn(activity)) {
      lockedTaps = 0;
      toggleCheat(titleView);
    }
  }

  private void setPage(int newPage) {
    int last = (numLevels - 1) / PER_PAGE;
    page = Math.max(0, Math.min(last, newPage));
    render();
  }

  private void render() {
    if (packLabel != null) {
      packLabel.setText(LevelPacks.name(activity, pack));
      StringBuilder dots = new StringBuilder();
      for (String id : packs) {
        if (dots.length() > 0) {
          dots.append(' ');
        }
        dots.append(id.equals(pack) ? '●' : '○');
      }
      packDots.setText(dots);
      int[] total = packStarTotal();
      packStars.setText((total[1] > 0) ?
          activity.getString(R.string.level_select_pack_stars,
                             total[0], total[1]) : "");
    }
    boolean hd = !Prefs.get(activity)
        .getBoolean(GameView.KEY_ORIGINAL_ART, false);
    for (int i = 0; i < PER_PAGE; i++) {
      int level = (page * PER_PAGE) + i;
      TextView t = cells[i];
      TextView under = cellScores[i];
      if (level >= numLevels) {
        t.setVisibility(android.view.View.INVISIBLE);
        under.setVisibility(android.view.View.INVISIBLE);
        continue;
      }
      t.setVisibility(android.view.View.VISIBLE);
      under.setVisibility(android.view.View.VISIBLE);
      // Stars and best score under the bubble; blank (keeping the
      // row's height) for levels not completed yet.
      HighscoreDO levelBest = best.get(level);
      if (levelBest != null) {
        int shots = levelBest.getShots();
        int stars = LevelPacks.stars(shots, parOf(level));
        String shotsText = activity.getResources().getQuantityString(
            R.plurals.level_select_cell_shots, shots, shots);
        if (stars > 0) {
          android.text.SpannableStringBuilder sb =
              new android.text.SpannableStringBuilder();
          sb.append(starText(stars));
          sb.setSpan(new android.text.style.ForegroundColorSpan(STAR_COLOR),
                     0, sb.length(), 0);
          sb.setSpan(new android.text.style.RelativeSizeSpan(1.25f),
                     0, sb.length(), 0);
          sb.append('\n').append(shotsText);
          under.setText(sb);
          under.setContentDescription(activity.getResources().getQuantityString(
              R.plurals.level_select_stars_desc, stars, stars) + ", " + shotsText);
        }
        else {
          under.setText(" \n" + shotsText);
          under.setContentDescription(shotsText);
        }
      }
      else {
        under.setText(" \n ");
        under.setContentDescription(null);
      }
      t.setText(Integer.toString(level + 1));
      int color = level % BUBBLE.length;
      boolean open = level <= highest;
      if (open) {
        // A preview of the level inside the bubble.
        t.setBackground(new LevelThumbDrawable(
            (levels != null) ? levels.getLevelAt(level) : null,
            activity.getResources().getDisplayMetrics().density));
      }
      else {
        // Locked: frozen, no preview (no spoilers).
        t.setBackgroundResource(hd ? FROZEN_HD[color] : FROZEN[color]);
      }
      t.setAlpha(open ? 1f : 0.45f);
      t.setEnabled(true);   // frozen ones count taps (cheat mode)
      // Yellow: the highest level reached (not completed yet).
      t.setTextColor((level == reached && !best.containsKey(level))
                     ? 0xFFFFE14D : Color.WHITE);
      // The current level: a gold ring and glow round its bubble, and a
      // gold number (the bubble keeps its size, so nothing is cut off).
      boolean isSelected = (level == selected);
      if (isSelected) {
        t.setTextColor(STAR_COLOR);
      }
      t.setForeground(isSelected ? new CurrentRing(
          activity.getResources().getDisplayMetrics().density) : null);
    }
    int pages = ((numLevels - 1) / PER_PAGE) + 1;
    pageLabel.setText(activity.getString(R.string.level_select_page,
                                         page + 1, pages));
    prev.setEnabled(page > 0);
    next.setEnabled(page < pages - 1);
    prev.setAlpha(prev.isEnabled() ? 1f : 0.4f);
    next.setAlpha(next.isEnabled() ? 1f : 0.4f);
  }
}
