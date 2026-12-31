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

package com.google.zxing;

/**
 * This class is used to help decode images from files which arrive as a grayscale
 * pixel array.
 *
 * @author dswitkin@google.com (Daniel Switkin)
 * @author Betaminos
 */
public class GrayscaleLuminanceSource extends LuminanceSource {

  private final byte[] luminances;
  private final int dataWidth;
  private final int dataHeight;
  private final int left;
  private final int top;

  /**
   * Wraps a packed grayscale image without copying the supplied bytes.
   * @throws IllegalArgumentException if dimensions are negative or a required pixel is absent
   */
  public GrayscaleLuminanceSource(int width, int height, byte[] pixels) {
    this(pixels, width, height, 0, 0, width, height);
  }

  private GrayscaleLuminanceSource(byte[] pixels,
                                   int dataWidth,
                                   int dataHeight,
                                   int left,
                                   int top,
                                   int width,
                                   int height) {
    super(width, height);
    checkPlane(pixels, dataWidth, dataHeight, left, top, width, height);
    this.luminances = pixels;
    this.dataWidth = dataWidth;
    this.dataHeight = dataHeight;
    this.left = left;
    this.top = top;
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
    if (width == 0) {
      return row;
    }
    int offset = (y + top) * dataWidth + left;
    System.arraycopy(luminances, offset, row, 0, width);
    return row;
  }

  @Override
  public byte[] getMatrix() {
    int width = getWidth();
    int height = getHeight();

    // If the caller asks for the entire underlying image, save the copy and give them the
    // original data. The docs specifically warn that result.length must be ignored.
    if (width == dataWidth && height == dataHeight) {
      return luminances;
    }

    int area = width * height;
    byte[] matrix = new byte[area];
    if (area == 0) {
      return matrix;
    }
    int inputOffset = top * dataWidth + left;

    // If the width matches the full width of the underlying data, perform a single copy.
    if (width == dataWidth) {
      System.arraycopy(luminances, inputOffset, matrix, 0, area);
      return matrix;
    }

    // Otherwise copy one cropped row at a time.
    for (int y = 0; y < height; y++) {
      int outputOffset = y * width;
      System.arraycopy(luminances, inputOffset, matrix, outputOffset, width);
      inputOffset += dataWidth;
    }
    return matrix;
  }

  @Override
  public boolean isCropSupported() {
    return true;
  }

  @Override
  public LuminanceSource crop(int left, int top, int width, int height) {
    checkCrop(left, top, width, height);
    return new GrayscaleLuminanceSource(luminances,
                                        dataWidth,
                                        dataHeight,
                                        this.left + left,
                                        this.top + top,
                                        width,
                                        height);
  }

  @Override
  public boolean isRotateSupported() {
    return true;
  }

  /** Rotate only the current view, keeping the original row stride for reads. */
  @Override
  public LuminanceSource rotateCounterClockwise() {
    int width = getWidth();
    int height = getHeight();
    byte[] rotated = new byte[width * height];
    if (rotated.length == 0) {
      return new GrayscaleLuminanceSource(height, width, rotated);
    }
    // Advance to the end of each tile without crossing either image boundary.
    int tileSize = 32;
    for (int by = 0; by < height; ) {
      int maxY = by + Math.min(tileSize, height - by);
      for (int bx = 0; bx < width; ) {
        int maxX = bx + Math.min(tileSize, width - bx);
        for (int x = bx; x < maxX; x++) {
          int dstRow = (width - 1 - x) * height;
          int srcIdx = (top + by) * dataWidth + left + x;
          for (int y = by; y < maxY; y++, srcIdx += dataWidth) {
            rotated[dstRow + y] = luminances[srcIdx];
          }
        }
        bx = maxX;
      }
      by = maxY;
    }
    return new GrayscaleLuminanceSource(height, width, rotated);
  }
}
