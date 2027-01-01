/*
 * Copyright 2024 ZXing authors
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

package com.google.zxing.client.j2se;

import com.google.zxing.LuminanceSource;

import org.junit.Assert;
import org.junit.Test;

import java.awt.image.BufferedImage;

/**
 * Tests {@link BufferedImageLuminanceSource}.
 */
public final class BufferedImageLuminanceSourceTest extends Assert {

  @Test
  public void testStripRowsClearOnlyTheVisiblePrefixAndKeepSnapshot() {
    BufferedImage input = new BufferedImage(7, 3, BufferedImage.TYPE_BYTE_GRAY);
    input.getRaster().setSample(3, 1, 0, 231);
    LuminanceSource rotated = new BufferedImageLuminanceSource(input, 1, 1, 5, 1).rotateCounterClockwise45();
    input.getRaster().setSample(3, 1, 0, 0);
    assertEquals(5, rotated.getWidth());
    assertEquals(5, rotated.getHeight());
    byte[] row = {7, 7, 7, 7, 7, 7};
    assertSame(row, rotated.getRow(2, row));
    assertArrayEquals(new byte[] {0, 0, -25, 0, 0, 7}, row);
    assertArrayEquals(new byte[] {0, 0, 0, 0, 0, 7}, rotated.getRow(0, row));
    assertArrayEquals(new byte[] {-25}, rotated.crop(1, 1, 3, 3).crop(1, 1, 1, 1).getMatrix());
    assertEquals(0, rotated.crop(5, 1, 0, 3).rotateCounterClockwise().getMatrix().length);
  }

  @Test
  public void testBothStripOrientationsAndCroppedQuarterTurns() {
    for (boolean vertical : new boolean[]{true, false}) {
      BufferedImage input = new BufferedImage(vertical ? 1 : 4, vertical ? 4 : 1, BufferedImage.TYPE_BYTE_GRAY);
      for (int i = 0; i < 4; i++) {
        input.getRaster().setSample(vertical ? 0 : i, vertical ? i : 0, 0, 10 + i);
      }
      LuminanceSource rotated = new BufferedImageLuminanceSource(input).rotateCounterClockwise45();
      assertArrayEquals(vertical ? new byte[]{0, 11, 0, 0} : new byte[]{0, 0, 12, 0}, rotated.getRow(1, null));
      LuminanceSource part = rotated.crop(1, 0, 2, 3);
      assertArrayEquals(vertical ? new byte[]{0, 0, 12, 0, 11, 0} : new byte[]{0, 12, 0, 0, 0, 11},
          part.rotateCounterClockwise().getMatrix());
      LuminanceSource turn = part;
      for (int i = 0; i < 4; i++) {
        turn = turn.rotateCounterClockwise();
      }
      assertArrayEquals(part.getMatrix(), turn.getMatrix());
    }
  }

  @Test
  public void testQuarterTurnOfColorCropRetainsAlphaAndOffsets() {
    BufferedImage image = new BufferedImage(7, 6, BufferedImage.TYPE_INT_ARGB);
    image.setRGB(3, 2, 0xFF000000);
    image.setRGB(4, 2, 0xFF555555);
    image.setRGB(3, 3, 0xFF333333);
    image.setRGB(4, 3, 0x00000000);
    LuminanceSource crop = new BufferedImageLuminanceSource(image, 2, 1, 4, 4).crop(1, 1, 2, 2);
    assertArrayEquals(new byte[] {85, -1, 0, 51}, crop.rotateCounterClockwise().getMatrix());
    assertArrayEquals(new byte[] {-1, 51}, crop.rotateCounterClockwise().crop(1, 0, 1, 2).getMatrix());
  }

  @Test
  public void testQuarterTurnOfEmptyColorView() {
    BufferedImage image = new BufferedImage(3, 5, BufferedImage.TYPE_INT_RGB);
    LuminanceSource rotated = new BufferedImageLuminanceSource(image, 3, 1, 0, 4).rotateCounterClockwise();
    assertEquals(4, rotated.getWidth());
    assertEquals(0, rotated.getHeight());
    assertArrayEquals(new byte[0], rotated.getMatrix());
  }

  @Test
  public void testRotationIgnoresPixelsOutsideCrop() {
    BufferedImage image = new BufferedImage(6, 5, BufferedImage.TYPE_BYTE_GRAY);
    LuminanceSource crop = new BufferedImageLuminanceSource(image).crop(1, 1, 4, 3).crop(1, 1, 2, 1);
    image.getRaster().setSample(2, 2, 0, 73);
    image.getRaster().setSample(3, 2, 0, 29);
    byte[] before = crop.rotateCounterClockwise45().getMatrix();
    for (int y = 0; y < image.getHeight(); y++) {
      for (int x = 0; x < image.getWidth(); x++) {
        if (y != 2 || x < 2 || x > 3) {
          image.getRaster().setSample(x, y, 0, 255);
        }
      }
    }
    assertArrayEquals(before, crop.rotateCounterClockwise45().getMatrix());
    LuminanceSource tight = new BufferedImageLuminanceSource(image.getSubimage(2, 2, 2, 1));
    assertArrayEquals(before, tight.rotateCounterClockwise45().getMatrix());
  }

  @Test
  public void testSinglePixelSurvivesRotation() {
    BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_BYTE_GRAY);
    image.getRaster().setSample(0, 0, 0, 99);
    LuminanceSource rotated = new BufferedImageLuminanceSource(image).rotateCounterClockwise45();
    assertEquals(1, rotated.getWidth());
    assertEquals(1, rotated.getHeight());
    assertArrayEquals(new byte[] {99}, rotated.getMatrix());
  }

  @Test
  public void testRotationKeepsCenterAndTurnsCounterClockwise() {
    BufferedImage image = new BufferedImage(3, 3, BufferedImage.TYPE_BYTE_GRAY);
    image.getRaster().setSample(1, 1, 0, 46);
    image.getRaster().setSample(2, 1, 0, 89);
    LuminanceSource rotated = new BufferedImageLuminanceSource(image).rotateCounterClockwise45();
    assertEquals(3, rotated.getWidth());
    assertEquals(3, rotated.getHeight());
    assertEquals(46, rotated.getRow(1, null)[1]);
    assertEquals(89, rotated.getRow(0, null)[2]);
  }

  @Test
  public void testEmptyCropStaysEmptyAfterRotation() {
    BufferedImage image = new BufferedImage(5, 5, BufferedImage.TYPE_BYTE_GRAY);
    LuminanceSource source = new BufferedImageLuminanceSource(image);
    assertEquals(0, source.crop(1, 1, 0, 3).rotateCounterClockwise45().getWidth());
    assertEquals(0, source.crop(1, 1, 3, 0).rotateCounterClockwise45().getHeight());
  }

  @Test
  public void testNestedCropUsesCurrentView() {
    LuminanceSource source =
        new BufferedImageLuminanceSource(new BufferedImage(3, 3, BufferedImage.TYPE_INT_RGB));
    LuminanceSource view = source.crop(1, 1, 1, 1);
    assertArrayEquals(view.getMatrix(), view.crop(0, 0, 1, 1).getMatrix());
    assertThrows(IllegalArgumentException.class, () -> view.crop(-1, 0, 1, 1));
    assertThrows(IllegalArgumentException.class, () -> view.crop(0, -1, 1, 1));
    assertThrows(IllegalArgumentException.class, () -> view.crop(0, 0, 2, 1));
    assertThrows(IllegalArgumentException.class, () -> view.crop(0, 0, 1, 2));
    assertThrows(IllegalArgumentException.class, () -> view.crop(1, 0, Integer.MAX_VALUE, 1));
  }

  @Test
  public void testInvalidCropRectangleOnGrayImage() {
    // Create a small TYPE_BYTE_GRAY image (10x10)
    BufferedImage grayImage = new BufferedImage(10, 10, BufferedImage.TYPE_BYTE_GRAY);
    
    // Request a crop rectangle that exceeds the image dimensions
    // left + width = 5 + 10 = 15 > 10 (image width)
    // top + height = 5 + 10 = 15 > 10 (image height)
    Assert.assertThrows(IllegalArgumentException.class, () ->
        new BufferedImageLuminanceSource(grayImage, 5, 5, 10, 10)
    );
  }

  @Test
  public void testInvalidCropRectangleOnColorImage() {
    // Create a small TYPE_INT_ARGB image (10x10)
    BufferedImage colorImage = new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB);
    
    // Same invalid crop rectangle
    Assert.assertThrows(IllegalArgumentException.class, () ->
        new BufferedImageLuminanceSource(colorImage, 5, 5, 10, 10)
    );
  }

  @Test
  public void testNegativeOffsetOnGrayImage() {
    BufferedImage grayImage = new BufferedImage(10, 10, BufferedImage.TYPE_BYTE_GRAY);
    Assert.assertThrows(IllegalArgumentException.class, () ->
        new BufferedImageLuminanceSource(grayImage, -1, 0, 5, 5)
    );
    Assert.assertThrows(IllegalArgumentException.class, () ->
        new BufferedImageLuminanceSource(grayImage, 0, -1, 5, 5)
    );
  }

  @Test
  public void testNegativeOffsetOnColorImage() {
    BufferedImage colorImage = new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB);
    Assert.assertThrows(IllegalArgumentException.class, () ->
        new BufferedImageLuminanceSource(colorImage, -1, 0, 5, 5)
    );
  }

  @Test
  public void testCropOffsetOverflowOnGrayImage() {
    BufferedImage grayImage = new BufferedImage(10, 10, BufferedImage.TYPE_BYTE_GRAY);
    // left + width overflows int and wraps negative, so an upper-bound-only check passes
    Assert.assertThrows(IllegalArgumentException.class, () ->
        new BufferedImageLuminanceSource(grayImage, Integer.MAX_VALUE, 0, 10, 5)
    );
  }

  @Test
  public void testValidCropRectangleOnGrayImage() {
    BufferedImage grayImage = new BufferedImage(10, 10, BufferedImage.TYPE_BYTE_GRAY);
    
    // Valid crop rectangle that fits within the image
    BufferedImageLuminanceSource source = new BufferedImageLuminanceSource(grayImage, 2, 2, 5, 5);
    assertEquals(5, source.getWidth());
    assertEquals(5, source.getHeight());
    
    // Should be able to read data without error
    byte[] row = source.getRow(0, null);
    assertEquals(5, row.length);
    
    byte[] matrix = source.getMatrix();
    assertEquals(25, matrix.length);
  }
}
