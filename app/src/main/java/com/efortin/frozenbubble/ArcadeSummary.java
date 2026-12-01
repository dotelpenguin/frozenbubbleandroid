/*
 *                 [[ Frozen-Bubble ]]
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * version 2 or 3, as published by the Free Software Foundation.
 */

package com.efortin.frozenbubble;

import java.util.Locale;
import java.util.Random;

import org.jfedor.frozenbubble.R;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The end of an Arcade game: "GAME OVER", the score in a big bubble
 * (counting up), "NEW BEST!" with a burst of sparkles and applause, or
 * the place on the leaderboard, the difficulty, and the stats in small
 * bubbles, with Play Again and Quit.
 */
public final class ArcadeSummary {
  private ArcadeSummary() {}

  /** What the game provides. */
  public interface Host {
    void playAgain();
    void quit();
    /** Play the applause (a new best score). */
    void applause();
  }

  /** What the game provides to the "Level cleared!" popup. */
  public interface LevelHost {
    void nextLevel();
    /** Play the level again (for more stars). */
    void playAgain();
    void quit();
    void applause();
  }

  /** What the game provides to the Daily Puzzle's popup. */
  public interface DailyHost {
    void playAgain();
    void quit();
    void applause();
  }

  private static final int STAR_ON  = 0xFFFFD34D;
  private static final int STAR_OFF = 0x66FFFFFF;

  /**
   * "Level 12 cleared!": the stars won (popping in one by one), then the
   * shots, par and time, and the level's best; then Next Level (or
   * Continue, after the pack's last level), Play Again and Quit.
   */
  public static View levelComplete(final Activity activity,
                                   final LevelResult r, boolean packEnd,
                                   final LevelHost host) {
    final float dp = activity.getResources().getDisplayMetrics().density;
    Typeface lg = titleFont(activity);

    LinearLayout root = new LinearLayout(activity);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = (int) (8 * dp);
    root.setPadding(pad, pad, pad, pad);

    root.addView(text(activity,
        activity.getString(R.string.level_done, r.level + 1),
        32, lg, 0xFFFFF6E1, 0xFF142864));

    // The stars, with room around them for sparkles.
    final int stars = r.stars();
    FrameLayout big = new FrameLayout(activity);
    final SparkleView sparkles = new SparkleView(activity);
    int bigW = (int) (260 * dp), bigH = (int) (110 * dp);
    big.addView(sparkles, new FrameLayout.LayoutParams(bigW, bigH));
    LinearLayout starRow = row(activity);
    starRow.setGravity(Gravity.CENTER);
    final TextView[] starViews = new TextView[3];
    for (int i = 0; i < 3; i++) {
      TextView t = text(activity, (i < stars) ? "\u2605" : "\u2606",
                        (i == 1) ? 72 : 60, Typeface.DEFAULT_BOLD,
                        (i < stars) ? STAR_ON : STAR_OFF, 0xFF5A2800);
      t.setPadding((int) (4 * dp), 0, (int) (4 * dp), 0);
      if (i < stars) {
        t.setScaleX(0f);
        t.setScaleY(0f);
      }
      starViews[i] = t;
      starRow.addView(t);
    }
    if (stars > 0) {
      starRow.setContentDescription(activity.getResources().getQuantityString(
          R.plurals.level_select_stars_desc, stars, stars));
      big.addView(starRow, new FrameLayout.LayoutParams(bigW, bigH,
                                                        Gravity.CENTER));
      root.addView(big, new LinearLayout.LayoutParams(bigW, bigH));
    }

    final TextView bestText = r.newBest ?
        text(activity, activity.getString(R.string.sum_new_best), 18, lg,
             0xFFFFE14D, 0xFF5A2800) : null;
    if (bestText != null) {
      bestText.setVisibility(View.INVISIBLE);
      root.addView(bestText);
    }

    // Shots, par and time, in small bubbles.
    LinearLayout row1 = row(activity);
    row1.addView(stat(activity, R.drawable.bubble_2_hd,
        Integer.toString(r.shots), R.string.sum_shots, lg));
    row1.addView(stat(activity, R.drawable.bubble_4_hd,
        (r.par > 0) ? Integer.toString(r.par) : "–", R.string.sum_par, lg));
    row1.addView(stat(activity, R.drawable.bubble_8_hd,
        (r.timeMs > 0) ? HighScores.time(r.timeMs) : "–", R.string.sum_time, lg));
    root.addView(row1);
    root.addView(text(activity, activity.getString(R.string.sum_best) + ": " +
        activity.getResources().getQuantityString(
            R.plurals.level_select_cell_shots, r.best, r.best),
        16, Typeface.DEFAULT_BOLD, Color.WHITE, Color.BLACK));

    Button next  = MenuButtons.create(activity,
        packEnd ? R.string.level_continue : R.string.next_level,
        v -> host.nextLevel());
    Button again = MenuButtons.create(activity, R.string.play_again,
                                      v -> host.playAgain());
    Button quit  = MenuButtons.create(activity, R.string.quit, v -> host.quit());
    for (Button b : new Button[] { next, again, quit }) {
      OptionsMenus.widen(b);
    }
    root.addView(MenuButtons.column(activity, next, again, quit));

    // The stars pop in one by one; with 3 stars or a new best, sparkles
    // (the applause already played when the level was won).
    final boolean cheer = (stars == 3) || r.newBest;
    Runnable finish = () -> {
      if (bestText != null) {
        bestText.setVisibility(View.VISIBLE);
        bestText.setScaleX(0f);
        bestText.setScaleY(0f);
        bestText.animate().scaleX(1f).scaleY(1f).setDuration(350)
            .setInterpolator(new OvershootInterpolator(2.5f)).start();
      }
      if (cheer) {
        sparkles.burst();
      }
    };
    if (stars == 0) {
      root.post(finish);
    }
    for (int i = 0; i < stars; i++) {
      final boolean last = (i == (stars - 1));
      starViews[i].animate().scaleX(1f).scaleY(1f)
          .setStartDelay(250 + (i * 280)).setDuration(320)
          .setInterpolator(new OvershootInterpolator(3f))
          .withEndAction(last ? finish : null).start();
    }
    return root;
  }

  /**
   * "Daily Puzzle solved!": the shots in a big bubble, the day's best
   * and the streak, then Play Again and Quit.
   */
  public static View dailyComplete(final Activity activity,
                                   DailyPuzzle.Result r,
                                   final DailyHost host) {
    final float dp = activity.getResources().getDisplayMetrics().density;
    Typeface lg = titleFont(activity);

    LinearLayout root = new LinearLayout(activity);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = (int) (8 * dp);
    root.setPadding(pad, pad, pad, pad);

    root.addView(text(activity, activity.getString(R.string.daily_done),
                      32, lg, 0xFFFFF6E1, 0xFF142864));

    FrameLayout big = new FrameLayout(activity);
    int bigSize = (int) (220 * dp);
    final SparkleView sparkles = new SparkleView(activity);
    big.addView(sparkles, new FrameLayout.LayoutParams(bigSize, bigSize));
    ImageView bubble = new ImageView(activity);
    bubble.setImageResource(R.drawable.bubble_4_hd);
    bubble.setScaleType(ImageView.ScaleType.FIT_CENTER);
    int bubbleSize = (int) (160 * dp);
    big.addView(bubble, new FrameLayout.LayoutParams(bubbleSize, bubbleSize,
                                                     Gravity.CENTER));
    final TextView shots = text(activity,
        activity.getResources().getQuantityString(
            R.plurals.level_select_cell_shots, r.shots, r.shots),
        28, lg, Color.WHITE, 0xFF5A2800);
    shots.setMaxWidth((int) (140 * dp));
    big.addView(shots, new FrameLayout.LayoutParams(bubbleSize, bubbleSize,
                                                    Gravity.CENTER));
    root.addView(big, new LinearLayout.LayoutParams(bigSize, bigSize));

    root.addView(text(activity, activity.getString(R.string.daily_best_today,
        activity.getResources().getQuantityString(
            R.plurals.level_select_cell_shots, r.best, r.best)),
        16, Typeface.DEFAULT_BOLD, Color.WHITE, Color.BLACK));
    root.addView(text(activity, activity.getResources().getQuantityString(
        R.plurals.daily_streak_days, r.streak, r.streak),
        20, lg, 0xFFFFE14D, 0xFF5A2800));

    Button again = MenuButtons.create(activity, R.string.play_again,
                                      v -> host.playAgain());
    Button quit  = MenuButtons.create(activity, R.string.quit, v -> host.quit());
    OptionsMenus.widen(again);
    OptionsMenus.widen(quit);
    root.addView(MenuButtons.column(activity, again, quit));

    shots.setScaleX(0f);
    shots.setScaleY(0f);
    shots.animate().scaleX(1f).scaleY(1f).setStartDelay(250).setDuration(400)
        .setInterpolator(new OvershootInterpolator(2.5f))
        .withEndAction(() -> {
          sparkles.burst();
          host.applause();
        }).start();
    return root;
  }

  /** What the game provides to the "Pack Complete!" popup. */
  public interface PackHost {
    void nextPack();
    void playAgain();
    void chooseLevel();
    void quit();
    void applause();
  }

  private static Typeface sTitleFont = null;

  /** Luckiest Guy (assets/fonts), the lettering of the "HD" logo. */
  public static Typeface titleFont(Context context) {
    if (sTitleFont == null) {
      try {
        sTitleFont = Typeface.createFromAsset(context.getAssets(),
                                              "fonts/LuckiestGuy.ttf");
      } catch (RuntimeException e) {
        sTitleFont = Typeface.DEFAULT_BOLD;
      }
    }
    return sTitleFont;
  }

  /**
   * The summary's view.
   * @param s - from GameThread.arcadeSummary(): score, popped, dropped,
   * bestCombo, shots, time, difficulty, rank.
   */
  public static View build(final Activity activity, Bundle s,
                           final Host host) {
    final float dp = activity.getResources().getDisplayMetrics().density;
    Typeface lg = titleFont(activity);

    LinearLayout root = new LinearLayout(activity);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = (int) (8 * dp);
    root.setPadding(pad, pad, pad, pad);

    TextView title = text(activity, activity.getString(R.string.game_over),
                          40, lg, 0xFFFFF6E1, 0xFF142864);
    root.addView(title);

    // The big bubble with the score, and room around it for sparkles.
    final long score = s.getLong("score");
    final int  rank  = s.getInt("rank");
    FrameLayout big = new FrameLayout(activity);
    int bigSize = (int) (250 * dp);
    final SparkleView sparkles = new SparkleView(activity);
    big.addView(sparkles, new FrameLayout.LayoutParams(bigSize, bigSize));
    ImageView bubble = new ImageView(activity);
    bubble.setImageResource(R.drawable.bubble_3_hd);
    bubble.setScaleType(ImageView.ScaleType.FIT_CENTER);
    int bubbleSize = (int) (190 * dp);
    big.addView(bubble, new FrameLayout.LayoutParams(bubbleSize, bubbleSize,
                                                     Gravity.CENTER));
    LinearLayout inBubble = new LinearLayout(activity);
    inBubble.setOrientation(LinearLayout.VERTICAL);
    inBubble.setGravity(Gravity.CENTER);
    // The score in a clean bold font (easier to read than the logo's).
    final TextView scoreText = text(activity, format(0), 38,
                                    Typeface.DEFAULT_BOLD, Color.WHITE,
                                    0xFF0A1E5A);
    inBubble.addView(scoreText);
    final TextView bestText;
    if (rank == 1) {
      bestText = text(activity, activity.getString(R.string.sum_new_best),
                      18, lg, 0xFFFFE14D, 0xFF5A2800);
    }
    else if (rank > 1) {
      bestText = text(activity, activity.getString(R.string.sum_rank, rank),
                      14, Typeface.DEFAULT_BOLD, Color.WHITE, 0xFF0A1E5A);
    }
    else {
      bestText = null;
    }
    if (bestText != null) {
      bestText.setVisibility(View.INVISIBLE);
      bestText.setMaxWidth((int) (150 * dp));
      inBubble.addView(bestText);
    }
    big.addView(inBubble, new FrameLayout.LayoutParams(bubbleSize, bubbleSize,
                                                       Gravity.CENTER));
    root.addView(big, new LinearLayout.LayoutParams(bigSize, bigSize));

    // The difficulty and its multiplier.
    int d = s.getInt("difficulty", org.jfedor.frozenbubble.LevelManager.NORMAL);
    root.addView(text(activity, activity.getString(R.string.opt_difficulty) +
        ": " + OptionsMenus.difficultyName(activity, d) +
        "  ·  ×" + half(org.jfedor.frozenbubble.LevelManager.scoreHalves(d)),
        16, Typeface.DEFAULT_BOLD, Color.WHITE,
        Color.BLACK));

    // The stats, in small bubbles: three, then two.
    int combo = s.getInt("bestCombo");
    LinearLayout row1 = row(activity);
    row1.addView(stat(activity, R.drawable.bubble_7_hd,
        Integer.toString(s.getInt("popped")), R.string.sum_popped, lg));
    row1.addView(stat(activity, R.drawable.bubble_4_hd,
        Integer.toString(s.getInt("dropped")), R.string.sum_dropped, lg));
    row1.addView(stat(activity, R.drawable.bubble_6_hd,
        (combo > 0) ? "×" + half(combo + 1) : "–", R.string.sum_best_combo, lg));
    root.addView(row1);
    LinearLayout row2 = row(activity);
    row2.addView(stat(activity, R.drawable.bubble_2_hd,
        Integer.toString(s.getInt("shots")), R.string.sum_shots, lg));
    row2.addView(stat(activity, R.drawable.bubble_8_hd,
        HighScores.time(s.getLong("time")), R.string.sum_time, lg));
    int streak = s.getInt("streak");
    row2.addView(stat(activity, R.drawable.bubble_3_hd,
        (streak > 1) ? Integer.toString(streak) : "–", R.string.sum_streak, lg));
    root.addView(row2);

    Button again = MenuButtons.create(activity, R.string.play_again,
                                      v -> host.playAgain());
    Button quit  = MenuButtons.create(activity, R.string.quit, v -> host.quit());
    OptionsMenus.widen(again);
    OptionsMenus.widen(quit);
    root.addView(MenuButtons.column(activity, again, quit));

    // The score counts up; then "NEW BEST!" pops in, with sparkles and
    // applause (or the place on the leaderboard shows).
    ValueAnimator count = ValueAnimator.ofFloat(0f, 1f);
    count.setDuration((score > 0) ? 1400 : 1);
    count.setStartDelay(250);
    count.setInterpolator(new DecelerateInterpolator(1.6f));
    count.addUpdateListener(a ->
        scoreText.setText(format(Math.round(score * (float) a.getAnimatedValue()))));
    count.addListener(new android.animation.AnimatorListenerAdapter() {
      @Override
      public void onAnimationEnd(android.animation.Animator a) {
        scoreText.setText(format(score));
        if (bestText != null) {
          bestText.setVisibility(View.VISIBLE);
          bestText.setScaleX(0f);
          bestText.setScaleY(0f);
          bestText.animate().scaleX(1f).scaleY(1f).setDuration(350)
              .setInterpolator(new OvershootInterpolator(2.5f)).start();
        }
        if (rank == 1) {
          sparkles.burst();
          host.applause();
        }
      }
    });
    count.start();
    return root;
  }

  /**
   * "Pack Complete!": the pack's name in a big bubble, with a burst of
   * sparkles and applause, then Next Pack (when there is one), Play
   * Again, Choose Level and Quit.
   * @param nextName - the next pack's name, or null for none.
   */
  public static View packComplete(final Activity activity, String packName,
                                  String nextName, final PackHost host) {
    final float dp = activity.getResources().getDisplayMetrics().density;
    Typeface lg = titleFont(activity);

    LinearLayout root = new LinearLayout(activity);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = (int) (8 * dp);
    root.setPadding(pad, pad, pad, pad);

    root.addView(text(activity, activity.getString(R.string.pack_done),
                      36, lg, 0xFFFFF6E1, 0xFF142864));

    FrameLayout big = new FrameLayout(activity);
    int bigSize = (int) (230 * dp);
    final SparkleView sparkles = new SparkleView(activity);
    big.addView(sparkles, new FrameLayout.LayoutParams(bigSize, bigSize));
    ImageView bubble = new ImageView(activity);
    bubble.setImageResource(R.drawable.bubble_5_hd);
    bubble.setScaleType(ImageView.ScaleType.FIT_CENTER);
    int bubbleSize = (int) (170 * dp);
    big.addView(bubble, new FrameLayout.LayoutParams(bubbleSize, bubbleSize,
                                                     Gravity.CENTER));
    TextView name = text(activity, packName, 30, lg, Color.WHITE, 0xFF5A2800);
    name.setMaxWidth((int) (150 * dp));
    big.addView(name, new FrameLayout.LayoutParams(bubbleSize, bubbleSize,
                                                   Gravity.CENTER));
    root.addView(big, new LinearLayout.LayoutParams(bigSize, bigSize));

    java.util.List<Button> buttons = new java.util.ArrayList<Button>();
    if (nextName != null) {
      buttons.add(MenuButtons.create(activity, R.string.next_pack,
                                     v -> host.nextPack()));
    }
    buttons.add(MenuButtons.create(activity, R.string.play_again,
                                   v -> host.playAgain()));
    buttons.add(MenuButtons.create(activity, R.string.level_select_title,
                                   v -> host.chooseLevel()));
    buttons.add(MenuButtons.create(activity, R.string.quit, v -> host.quit()));
    for (Button b : buttons) {
      OptionsMenus.widen(b);
    }
    root.addView(MenuButtons.column(activity, buttons.toArray(new Button[0])));

    // The pack's name pops in, then sparkles and applause.
    name.setScaleX(0f);
    name.setScaleY(0f);
    name.animate().scaleX(1f).scaleY(1f).setStartDelay(250).setDuration(400)
        .setInterpolator(new OvershootInterpolator(2.5f))
        .withEndAction(() -> {
          sparkles.burst();
          host.applause();
        }).start();
    return root;
  }

  private static String format(long n) {
    return HighScores.points(n);
  }

  /** n / 2 as "1", "1.5", "2"... */
  private static String half(int n) {
    return ((n % 2) == 0) ? Integer.toString(n / 2) : (n / 2) + ".5";
  }

  private static TextView text(Context c, String s, int sizeDp, Typeface face,
                               int colour, int shadow) {
    TextView t = new TextView(c);
    float dp = c.getResources().getDisplayMetrics().density;
    t.setText(s);
    t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, sizeDp);
    t.setTypeface(face);
    t.setTextColor(colour);
    t.setShadowLayer(3 * dp, 0, 1.5f * dp, shadow);
    t.setGravity(Gravity.CENTER);
    return t;
  }

  private static LinearLayout row(Context c) {
    LinearLayout r = new LinearLayout(c);
    r.setOrientation(LinearLayout.HORIZONTAL);
    r.setGravity(Gravity.CENTER_HORIZONTAL);
    return r;
  }

  /** A stat: its value in a small bubble, its name under it. */
  private static View stat(Context c, int bubbleId, String value, int labelId,
                           Typeface lg) {
    float dp = c.getResources().getDisplayMetrics().density;
    LinearLayout cell = new LinearLayout(c);
    cell.setOrientation(LinearLayout.VERTICAL);
    cell.setGravity(Gravity.CENTER_HORIZONTAL);
    int size = (int) (66 * dp);
    FrameLayout f = new FrameLayout(c);
    ImageView b = new ImageView(c);
    b.setImageResource(bubbleId);
    b.setScaleType(ImageView.ScaleType.FIT_CENTER);
    f.addView(b, new FrameLayout.LayoutParams(size, size));
    TextView v = text(c, value, 17, Typeface.DEFAULT_BOLD, Color.WHITE,
                      Color.BLACK);
    f.addView(v, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
    cell.addView(f, new LinearLayout.LayoutParams(size, size));
    TextView label = text(c, c.getString(labelId), 12, Typeface.DEFAULT_BOLD,
                          Color.WHITE, Color.BLACK);
    label.setMaxLines(2);
    label.setEllipsize(TextUtils.TruncateAt.END);
    cell.addView(label);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
        (int) (96 * dp), LinearLayout.LayoutParams.WRAP_CONTENT);
    lp.setMargins((int) (2 * dp), (int) (4 * dp), (int) (2 * dp), (int) (2 * dp));
    cell.setLayoutParams(lp);
    return cell;
  }

  /** A burst of sparkles flying out from the big bubble. */
  private static final class SparkleView extends View {
    private static final int COUNT = 32;
    private static final int[] COLOURS = {
      0xFFFFFFFF, 0xFFFFE14D, 0xFFB8F0FF, 0xFFFFF6C8,
    };
    private final float[] angle = new float[COUNT];
    private final float[] speed = new float[COUNT];
    private final float[] delay = new float[COUNT];
    private final float[] size  = new float[COUNT];
    private final int[]   colour = new int[COUNT];
    private final Paint   paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float t = -1f;   // -1: nothing to draw

    SparkleView(Context c) {
      super(c);
      float dp = c.getResources().getDisplayMetrics().density;
      Random r = new Random();
      for (int i = 0; i < COUNT; i++) {
        angle[i]  = (float) (r.nextFloat() * Math.PI * 2);
        speed[i]  = 0.6f + (0.6f * r.nextFloat());
        delay[i]  = 0.35f * r.nextFloat();
        size[i]   = (3 + (4 * r.nextFloat())) * dp;
        colour[i] = COLOURS[r.nextInt(COLOURS.length)];
      }
      paint.setStrokeCap(Paint.Cap.ROUND);
    }

    void burst() {
      ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
      a.setDuration(1600);
      a.addUpdateListener(v -> {
        t = (float) v.getAnimatedValue();
        invalidate();
      });
      a.addListener(new android.animation.AnimatorListenerAdapter() {
        @Override
        public void onAnimationEnd(android.animation.Animator x) {
          t = -1f;
          invalidate();
        }
      });
      a.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
      if (t < 0) {
        return;
      }
      float cx = getWidth() / 2f;
      float cy = getHeight() / 2f;
      float r0 = Math.min(cx, cy) * 0.62f;   // the bubble's edge
      float r1 = Math.min(cx, cy) * 0.98f;
      for (int i = 0; i < COUNT; i++) {
        float p = (t - delay[i]) / (1f - delay[i]);
        if (p <= 0) {
          continue;
        }
        float dist = r0 + ((r1 - r0) * Math.min(1f, p * speed[i]));
        float x = cx + (float) (Math.cos(angle[i]) * dist);
        float y = cy + (float) (Math.sin(angle[i]) * dist);
        int alpha = (int) (255 * Math.max(0f, 1f - p));
        paint.setColor(colour[i]);
        paint.setAlpha(alpha);
        float s = size[i] * (1f - (0.4f * p));
        // A four-pointed star: a cross and a dot.
        paint.setStrokeWidth(s * 0.35f);
        canvas.drawLine(x - s, y, x + s, y, paint);
        canvas.drawLine(x, y - s, x, y + s, paint);
        canvas.drawCircle(x, y, s * 0.35f, paint);
      }
    }
  }
}
