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

package org.jfedor.frozenbubble;

import android.graphics.Canvas;
import android.os.Bundle;

public class Compressor {
  private static final int SCROLL_START = 6;
  private static final int BAR_L_X      = 235;
  private static final int BAR_R_X      = 391;
  private static final int BAR_Y        = 28;
  private static final int BAR_Y_ADJ    = -4;
  private static final int HEAD_X       = 160;
  private static final int HEAD_Y_ADJ   = -7;
  // First row of the head image that is solid all the way across
  // (the wooden bar); everything above it is partly transparent.
  private static final int HEAD_BAR_TOP = 42;

  private BmpWrap compressor;
  private BmpWrap compressorHead;
  private double moveDown;
  private float scroll;   // steps (× speed) since the last pixel
  private int scrollMax;
  /** Arcade row speed: 1 normally, faster for Ludicrous. */
  private float speed = 1f;
  private int steps;

  public Compressor(BmpWrap compressorHead, BmpWrap compressor) {
    init();
    setBitmaps(compressorHead, compressor);
  }

  /**
   * One game step of the Arcade field's creep: a pixel every
   * (scrollMax + 2) steps at speed 1 (as before), sooner when faster.
   * @return whether it moved a pixel this step.
   */
  public boolean checkScroll() {
    float cycle = scrollMax + 2;
    scroll += speed;
    if (scroll >= cycle) {
      scroll -= cycle;
      moveDown += 1.;
      return true;
    }
    return false;
  }

  /** How fast the Arcade field creeps (1: normal). */
  public void setSpeed(float speed) {
    this.speed = speed;
  }

  /**
   * How far (0 to 1 game pixel) the Arcade field has crept toward its
   * next one-pixel step, so it can be drawn sliding smoothly instead of
   * jumping a pixel every few steps.
   * @param alpha - progress through the current game step (0 to 1).
   */
  public float scrollFraction(float alpha) {
    float cycle = scrollMax + 2;   // checkScroll() steps once per cycle
    return Math.max(0f, Math.min(1f, (scroll + (alpha * speed)) / cycle));
  }

  public double getMoveDown() {
    return moveDown;
  }

  public int getSteps() {
    return steps;
  }

  /**
   * @return the game Y coordinate of the top of the compressor head's
   * solid wooden bar.
   */
  public int getBarTopY() {
    return (BAR_Y * steps) + HEAD_Y_ADJ + HEAD_BAR_TOP;
  }

  public void init() {
    moveDown  = 0.;
    scroll    = 0;
    scrollMax = SCROLL_START;
    steps     = 0;
  }

  public void moveDown() {
    moveDown += 28.;
    steps++;
  }

  public void moveDownSubtract(double subtract) {
    moveDown -= subtract;
  }

  public void paint(Canvas c, double scale, int dx, int dy) {
    for (int i = 0; i < steps; i++) {
      Sprite.blit(c, compressor.bmp,
                  (float)(BAR_L_X * scale + dx),
                  (float)((BAR_Y * i + BAR_Y_ADJ) * scale + dy),
                  compressor.assetScale);
      Sprite.blit(c, compressor.bmp,
                  (float)(BAR_R_X * scale + dx),
                  (float)((BAR_Y * i + BAR_Y_ADJ) * scale + dy),
                  compressor.assetScale);
    }
    Sprite.blit(c, compressorHead.bmp,
                (float)(HEAD_X * scale + dx),
                (float)((BAR_Y * steps + HEAD_Y_ADJ) * scale + dy),
                compressorHead.assetScale);
  }

  public void restoreState(Bundle map, int id) {
    moveDown  = map.getDouble(String.format("%d-compressor-moveDown", id));
    scroll    = map.getInt(String.format("%d-compressor-scroll", id));
    scrollMax = map.getInt(String.format("%d-compressor-scrollMax", id));
    steps     = map.getInt(String.format("%d-compressor-steps", id));
  }

  public void saveState(Bundle map, int id) {
    map.putDouble(String.format("%d-compressor-moveDown", id), moveDown);
    map.putInt(String.format("%d-compressor-scroll", id), (int) scroll);
    map.putInt(String.format("%d-compressor-scrollMax", id), scrollMax);
    map.putInt(String.format("%d-compressor-steps", id), steps);
    map.putInt(String.format("%d-compressor-steps", id), steps);
  }

  public void setBitmaps(BmpWrap compressorHead, BmpWrap compressor) {
    this.compressorHead = compressorHead;
    this.compressor     = compressor;
  }
};
