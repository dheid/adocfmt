/*
 * Copyright 2026 Daniel Heid
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.drjekyll.adocfmt.internal.block;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.internal.text.AsciiWhitespace;

/**
 * Normalises block delimiter lines to the canonical four-character form.
 *
 * <p>Any delimiter line longer than four characters (e.g. {@code --------}) is shortened to exactly
 * four (e.g. {@code ----}). Delimiter lines that form a setext heading underline are left
 * unchanged.
 */
@RequiredArgsConstructor
public class BlockNormalizer implements Runnable {

  private final List<String> lines;

  /** Performs the block delimiter normalisation transformation. */
  @Override
  public void run() {
    BlockTracker bt = new BlockTracker();

    for (int i = 0; i < lines.size(); i++) {
      String line = lines.get(i);
      if (bt.isOpen()) {
        String closed = bt.tryClose(line);
        if (closed != null) {
          normalizeClosing(i, closed);
        }
      } else if (BlockDelimiter.isBlockDelimiter(line)) {
        openBlock(bt, i);
      }
    }
  }

  private void normalizeClosing(int index, String closed) {
    if ("|".equals(closed)) {
      normalizeTableDelimiter(index);
    } else if (!"`".equals(closed)) {
      lines.set(index, closed.repeat(4));
    }
  }

  private void normalizeTableDelimiter(int index) {
    if (lines.get(index).length() > 4) {
      lines.set(index, "|===");
    }
  }

  private void openBlock(BlockTracker bt, int index) {
    String line = lines.get(index);
    if (BlockDelimiter.isTableDelimiter(line)) {
      normalizeTableDelimiter(index);
      bt.open(lines.get(index));
    } else if (line.charAt(0) == '`' || line.length() <= 4) {
      bt.open(line);
    } else if (!isSetextUnderline(index)) {
      lines.set(index, String.valueOf(line.charAt(0)).repeat(4));
      bt.open(lines.get(index));
    }
  }

  private boolean isSetextUnderline(int index) {
    if (index == 0) {
      return false;
    }
    String previous = lines.get(index - 1);
    return !AsciiWhitespace.isBlank(previous)
        && SetextUnderlineDetector.detectSetextUnderline(previous, lines.get(index)) != null;
  }
}
