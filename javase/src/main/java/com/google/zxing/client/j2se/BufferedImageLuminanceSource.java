/*
 * Copyright 2009 ZXing authors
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

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;
import java.util.Arrays;

/**
 * This LuminanceSource implementation is meant for J2SE clients and our blackbox unit tests.
 *
 * @author dswitkin@google.com (Daniel Switkin)
 * @author Sean Owen
 * @author code@elektrowolle.de (Wolfgang Jung)
 */
public final class BufferedImageLuminanceSource extends LuminanceSource {

  private static final double MINUS_45_IN_RADIANS = -0.7853981633974483; // Math.toRadians(-45.0)

  // Ordinary images use the full raster. A rotated strip stores one diagonal as a single row.
  private static final int DENSE = -1;
  private final int diagonalTurns;
  private final BufferedImage image;
  private final int left;
  private final int top;

  public BufferedImageLuminanceSource(BufferedImage image) {
    this(image, 0, 0, image.getWidth(), image.getHeight());
  }

  public BufferedImageLuminanceSource(BufferedImage image, int left, int top, int width, int height) {
    super(width, height);
    diagonalTurns = DENSE;

    int sourceWidth = image.getWidth();
    int sourceHeight = image.getHeight();
    if (left < 0 || top < 0 || width < 0 || height < 0 ||
        width > sourceWidth - left || height > sourceHeight - top) {
      throw new IllegalArgumentException("Crop rectangle does not fit within image data.");
    }

    if (image.getType() == BufferedImage.TYPE_BYTE_GRAY) {
      this.image = image;
      this.left = left;
      this.top = top;
    } else {
      // Only the requested pixels need a gray backing store. Java2D needs positive dimensions.
      this.left = 0;
      this.top = 0;
      this.image = new BufferedImage(Math.max(1, width), Math.max(1, height), BufferedImage.TYPE_BYTE_GRAY);

      WritableRaster raster = this.image.getRaster();
      int[] buffer = new int[width];
      for (int y = 0; y < height && width > 0; y++) {
        image.getRGB(left, top + y, width, 1, buffer, 0, width);
        for (int x = 0; x < width; x++) {
          int pixel = buffer[x];

          // The color of fully-transparent pixels is irrelevant. They are often, technically, fully-transparent
          // black (0 alpha, and then 0 RGB). They are often used, of course as the "white" area in a
          // barcode image. Force any such pixel to be white:
          if ((pixel & 0xFF000000) == 0) {
            // white, so we know its luminance is 255
            buffer[x] = 0xFF;
          } else {
            // .299R + 0.587G + 0.114B (YUV/YIQ for PAL and NTSC),
            // (306*R) >> 10 is approximately equal to R*0.299, and so on.
            // 0x200 >> 10 is 0.5, it implements rounding.
            buffer[x] =
              (306 * ((pixel >> 16) & 0xFF) +
                601 * ((pixel >> 8) & 0xFF) +
                117 * (pixel & 0xFF) +
                0x200) >> 10;
          }
        }
        raster.setPixels(0, y, width, 1, buffer);
      }
    }
  }

  private BufferedImageLuminanceSource(BufferedImage samples, int turns, int left, int top, int width, int height) {
    super(width, height);
    this.image = samples;
    this.diagonalTurns = turns;
    this.left = left;
    this.top = top;
  }

  /** Write the one possible sample for a visible row. The caller cleared the background. */
  private void copyDiagonal(int y, byte[] target, int offset) {
    int last = image.getWidth() - 1;
    int column = (diagonalTurns & 1) == 0 ? top + y : last - (top + y);
    int x = column - left;
    if (x >= 0 && x < getWidth()) {
      int index = diagonalTurns < 2 ? column : last - column;
      target[offset + x] = (byte) image.getRaster().getSample(index, 0, 0);
    }
  }

  @Override
  public byte[] getRow(int y, byte[] row) {
    if (y < 0 || y >= getHeight()) {
      throw new IllegalArgumentException("Requested row is outside the image: " + y);
    }
    int width = getWidth();
    if (row == null || row.length < width) {
      row = new byte[width];
    }
    if (diagonalTurns != DENSE) {
      Arrays.fill(row, 0, width, (byte) 0);
      copyDiagonal(y, row, 0);
      return row;
    }
    // The underlying raster of image consists of bytes with the luminance values
    image.getRaster().getDataElements(left, top + y, width, 1, row);
    return row;
  }

  @Override
  public byte[] getMatrix() {
    int width = getWidth();
    int height = getHeight();
    int area = width * height;
    byte[] matrix = new byte[area];
    if (diagonalTurns != DENSE) {
      for (int y = 0; y < height; y++) {
        copyDiagonal(y, matrix, y * width);
      }
      return matrix;
    }
    // The underlying raster of image consists of area bytes with the luminance values
    image.getRaster().getDataElements(left, top, width, height, matrix);
    return matrix;
  }

  @Override
  public boolean isCropSupported() {
    return true;
  }

  @Override
  public LuminanceSource crop(int left, int top, int width, int height) {
    if (left < 0 || top < 0 || width < 0 || height < 0 ||
        left > getWidth() || top > getHeight() ||
        width > getWidth() - left || height > getHeight() - top) {
      throw new IllegalArgumentException("Crop rectangle does not fit within image data.");
    }
    if (diagonalTurns != DENSE) {
      return new BufferedImageLuminanceSource(image, diagonalTurns, this.left + left, this.top + top, width, height);
    }
    return new BufferedImageLuminanceSource(image, this.left + left, this.top + top, width, height);
  }

  /**
   * This is always true, since the image is a gray-scale image.
   *
   * @return true
   */
  @Override
  public boolean isRotateSupported() {
    return true;
  }

  /** Rotate this view into a new raster with swapped dimensions, independent of the parent area. */
  @Override
  public LuminanceSource rotateCounterClockwise() {
    int width = getWidth();
    int height = getHeight();
    if (diagonalTurns != DENSE) {
      return new BufferedImageLuminanceSource(image, (diagonalTurns + 1) % 4, top,
          image.getWidth() - left - width, height, width);
    }
    BufferedImage rotated = new BufferedImage(Math.max(1, height), Math.max(1, width),
        BufferedImage.TYPE_BYTE_GRAY);
    if (width != 0 && height != 0) {
      AffineTransform transform = new AffineTransform(0.0, -1.0, 1.0, 0.0, 0.0, width);
      Graphics2D graphics = rotated.createGraphics();
      try {
        graphics.drawImage(image.getSubimage(left, top, width, height), transform, null);
      } finally {
        graphics.dispose();
      }
    }
    return new BufferedImageLuminanceSource(rotated, 0, 0, height, width);
  }

  /**
   * A one-pixel strip intersects only one diagonal of destination pixel centers.
   * Sample the long axis through the inverse 45-degree transform, using the same
   * half-pixel centers and black border as the Java2D path. Own the samples so
   * subsequent edits to the caller's raster cannot change a rotated view.
   */
  private LuminanceSource rotateStrip(int side) {
    byte[] strip = getMatrix();
    BufferedImage samples = new BufferedImage(side, 1, BufferedImage.TYPE_BYTE_GRAY);
    WritableRaster raster = samples.getRaster();
    for (int x = 0; x < side; x++) {
      int index = (int) Math.floor(side / 2.0 + (2 * x + 1 - side) / Math.sqrt(2.0));
      if (index >= 0 && index < side) {
        raster.setSample(x, 0, 0, strip[index] & 0xFF);
      }
    }
    return new BufferedImageLuminanceSource(samples, getWidth() == 1 ? 0 : 1, 0, 0, side, side);
  }

  /** Materialize a diagonal only when another arbitrary-angle transform needs its visible rectangle. */
  private BufferedImage rotationInput() {
    if (diagonalTurns == DENSE) {
      return image.getSubimage(left, top, getWidth(), getHeight());
    }
    BufferedImage view = new BufferedImage(getWidth(), getHeight(), BufferedImage.TYPE_BYTE_GRAY);
    byte[] row = new byte[getWidth()];
    for (int y = 0; y < getHeight(); y++) {
      view.getRaster().setDataElements(0, y, getWidth(), 1, getRow(y, row));
    }
    return view;
  }

  /**
   * Rotates only this view about its center, clipping to a square as wide as its longer side.
   * Pixels outside the view are never sampled. An empty view stays empty.
   * For a one-pixel strip, row reads use linear storage. Requesting the complete
   * matrix or rotating the full square by another 45 degrees needs square storage.
   */
  @Override
  public LuminanceSource rotateCounterClockwise45() {
    int width = getWidth();
    int height = getHeight();
    if (width == 0 || height == 0) {
      return crop(0, 0, width, height);
    }

    int side = Math.max(width, height);
    // Keep the original raster validation for squares outside the packed matrix limit.
    if ((width == 1 || height == 1) && side <= Integer.MAX_VALUE / side) {
      return rotateStrip(side);
    }
    BufferedImage rotated = new BufferedImage(side, side, BufferedImage.TYPE_BYTE_GRAY);
    AffineTransform transform = AffineTransform.getTranslateInstance(side / 2.0, side / 2.0);
    transform.rotate(MINUS_45_IN_RADIANS);
    transform.translate(-width / 2.0, -height / 2.0);
    Graphics2D graphics = rotated.createGraphics();
    try {
      graphics.drawImage(rotationInput(), transform, null);
    } finally {
      graphics.dispose();
    }
    return new BufferedImageLuminanceSource(rotated);
  }

}
