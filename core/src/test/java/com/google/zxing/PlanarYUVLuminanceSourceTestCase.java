/*
 * Copyright 2014 ZXing authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.zxing;

import org.junit.Assert;
import org.junit.Test;

/**
 * Tests {@link PlanarYUVLuminanceSource}.
 */
public final class PlanarYUVLuminanceSourceTestCase extends Assert {

  private static final byte[] YUV = {
      0,  1,  1,  2,  3,  5,
      8, 13, 21, 34, 55, 89,
      0,  -1,  -1,  -2,  -3,  -5,
      -8, -13, -21, -34, -55, -89,
      127, 127, 127, 127, 127, 127,
      127, 127, 127, 127, 127, 127,
  };
  private static final int COLS = 6;
  private static final int ROWS = 4;
  private static final byte[] Y = new byte[COLS * ROWS];
  static {
    System.arraycopy(YUV, 0, Y, 0, Y.length);
  }

  @Test
  public void testTruncatedFrameCannotBePartlyReversed() {
    byte[] bytes = {1, 2, 3};
    try {
      assertThrows(IllegalArgumentException.class, () ->
          new PlanarYUVLuminanceSource(bytes, 2, 2, 0, 0, 2, 2, true));
    } finally {
      assertArrayEquals(new byte[] {1, 2, 3}, bytes);
    }
  }

  @Test
  public void testRejectsAnUnreadableLastSample() {
    assertThrows(IllegalArgumentException.class, () ->
        new PlanarYUVLuminanceSource(new byte[6], 4, 3, 1, 0, 2, 2, false));
    assertThrows(IllegalArgumentException.class, () ->
        new PlanarYUVLuminanceSource(new byte[5], Integer.MAX_VALUE, 4, 0, 2, 1, 1, false));
    assertThrows(IllegalArgumentException.class, () ->
        new PlanarYUVLuminanceSource(new byte[5], Integer.MIN_VALUE, 1, 1, 0, 1, 1, false));
    assertThrows(IllegalArgumentException.class, () ->
        new PlanarYUVLuminanceSource(null, 1, 1, 0, 0, 1, 1, false));
  }

  @Test
  public void testPartialFrameNeedsOnlyTheVisibleSpan() {
    byte[] bytes = {0, 1, 2, 3, 4, 5, 6};
    LuminanceSource source = new PlanarYUVLuminanceSource(bytes, 4, 3, 1, 0, 2, 2, true);
    assertArrayEquals(new byte[] {0, 2, 1, 3, 4, 6, 5}, bytes);
    assertArrayEquals(new byte[] {2, 1, 6, 5}, source.getMatrix());
    assertArrayEquals(new byte[] {1, 5}, source.crop(1, 0, 1, 2).getMatrix());
  }

  @Test
  public void testEmptyViewDoesNotReadAnAbsentStride() {
    PlanarYUVLuminanceSource source =
        new PlanarYUVLuminanceSource(new byte[0], 6, 7, 4, 3, 0, 2, true);
    assertArrayEquals(new byte[0], source.getRow(1, null));
    assertArrayEquals(new byte[0], source.getMatrix());
    assertArrayEquals(new int[0], source.renderThumbnail());
  }

  @Test
  public void testNestedCropUsesCurrentView() {
    LuminanceSource source =
        new PlanarYUVLuminanceSource(new byte[9], 3, 3, 0, 0, 3, 3, false);
    LuminanceSource view = source.crop(1, 1, 1, 1);
    assertArrayEquals(view.getMatrix(), view.crop(0, 0, 1, 1).getMatrix());
    assertThrows(IllegalArgumentException.class, () -> view.crop(-1, 0, 1, 1));
    assertThrows(IllegalArgumentException.class, () -> view.crop(0, -1, 1, 1));
    assertThrows(IllegalArgumentException.class, () -> view.crop(0, 0, 2, 1));
    assertThrows(IllegalArgumentException.class, () -> view.crop(0, 0, 1, 2));
    assertThrows(IllegalArgumentException.class, () -> view.crop(1, 0, Integer.MAX_VALUE, 1));
  }

  @Test
  public void testNoCrop() {
    PlanarYUVLuminanceSource source =
        new PlanarYUVLuminanceSource(YUV, COLS, ROWS, 0, 0, COLS, ROWS, false);
    assertEquals(Y, 0, source.getMatrix(), 0, Y.length);
    for (int r = 0; r < ROWS; r++) {
      assertEquals(Y, r * COLS, source.getRow(r, null), 0, COLS);
    }
  }

  @Test
  public void testCrop() {
    PlanarYUVLuminanceSource source =
        new PlanarYUVLuminanceSource(YUV, COLS, ROWS, 1, 1, COLS - 2, ROWS - 2, false);
    assertTrue(source.isCropSupported());
    byte[] cropMatrix = source.getMatrix();
    for (int r = 0; r < ROWS - 2; r++) {
      assertEquals(Y, (r + 1) * COLS + 1, cropMatrix, r * (COLS - 2), COLS - 2);
    }
    for (int r = 0; r < ROWS - 2; r++) {
      assertEquals(Y, (r + 1) * COLS + 1, source.getRow(r, null), 0, COLS - 2);
    }
  }

  @Test
  public void testThumbnail() {
    PlanarYUVLuminanceSource source =
        new PlanarYUVLuminanceSource(YUV, COLS, ROWS, 0, 0, COLS, ROWS, false);
    assertArrayEquals(
        new int[] { 0xFF000000, 0xFF010101, 0xFF030303, 0xFF000000, 0xFFFFFFFF, 0xFFFDFDFD },
        source.renderThumbnail());
  }

  @Test(expected = IllegalArgumentException.class)
  public void testNegativeCrop() {
    new PlanarYUVLuminanceSource(YUV, COLS, ROWS, -1, 0, COLS, ROWS, false);
  }

  @Test(expected = IllegalArgumentException.class)
  public void testOverflowCrop() {
    new PlanarYUVLuminanceSource(YUV, COLS, ROWS, 1, 0, Integer.MAX_VALUE, ROWS, false);
  }

  private static void assertEquals(byte[] expected, int expectedFrom,
                                   byte[] actual, int actualFrom,
                                   int length) {
    for (int i = 0; i < length; i++) {
      assertEquals(expected[expectedFrom + i], actual[actualFrom + i]);
    }
  }

}
