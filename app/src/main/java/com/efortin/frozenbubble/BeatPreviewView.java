/*
 *                 [[ Frozen-Bubble ]]
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * version 2 or 3, as published by the Free Software Foundation.
 */

package com.efortin.frozenbubble;

import org.jfedor.frozenbubble.Effects;
import org.jfedor.frozenbubble.R;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * The Beat Pulse menu's preview: a row of the game's bubbles that pulse
 * to the music playing now, with the menu's current Strength, Pulses
 * and Timing, so a change shows straight away.
 */
public class BeatPreviewView extends View {

  private static final int[] BUBBLES = {
    R.drawable.bubble_3_hd, R.drawable.bubble_5_hd, R.drawable.bubble_7_hd,
    R.drawable.bubble_6_hd, R.drawable.bubble_8_hd,
  };

  private final Bitmap[] bitmaps = new Bitmap[BUBBLES.length];
  private final Paint    paint   = new Paint(Paint.FILTER_BITMAP_FLAG |
                                             Paint.ANTI_ALIAS_FLAG);
  private final RectF    dst     = new RectF();
  private final float    dp;

  public BeatPreviewView(Context context) {
    super(context);
    dp = context.getResources().getDisplayMetrics().density;
    for (int i = 0; i < BUBBLES.length; i++) {
      try {
        bitmaps[i] = BitmapFactory.decodeResource(context.getResources(),
                                                  BUBBLES[i]);
      } catch (RuntimeException | OutOfMemoryError e) {
        bitmaps[i] = null;
      }
    }
    setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  }

  @Override
  protected void onMeasure(int widthSpec, int heightSpec) {
    // Five bubbles of 44 dp with room to swell.
    setMeasuredDimension((int) (300 * dp), (int) (64 * dp));
  }

  @Override
  protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    float scale = Effects.previewScale();
    float size  = 44 * dp;
    float gap   = (getWidth() - (BUBBLES.length * size)) / (BUBBLES.length + 1);
    float cy    = getHeight() / 2f;
    for (int i = 0; i < bitmaps.length; i++) {
      if (bitmaps[i] == null) {
        continue;
      }
      float cx   = gap + (size / 2f) + (i * (size + gap));
      float half = (size * scale) / 2f;
      dst.set(cx - half, cy - half, cx + half, cy + half);
      canvas.drawBitmap(bitmaps[i], null, dst, paint);
    }
    // Keep drawing while it is on screen, in step with the display.
    postInvalidateOnAnimation();
  }
}
