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
package org.drjekyll.adocfmt.internal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.internal.block.BlockDelimiter;
import org.drjekyll.adocfmt.internal.block.BlockTracker;
import org.drjekyll.adocfmt.internal.setext.SetextUnderlineDetector;
import org.jspecify.annotations.Nullable;

/**
 * Ensures that every section heading is surrounded by exactly one blank line.
 *
 * <p>Handles both ATX-style ({@code == Heading}) and setext-style ({@code Heading\n-------})
 * headings. A blank line is inserted before the heading when the preceding line is non-empty, and
 * after the heading when the following line is non-empty. The document title (ATX {@code = Title}
 * or setext with {@code =====} underline) is left untouched. Lines inside delimited blocks are left
 * untouched.
 */
@RequiredArgsConstructor
public class HeadingBlankLinesEnsurer implements Runnable {
  private final List<String> lines;

  /** Performs the heading blank-line insertion transformation. */
  @Override
  public void run() {
    List<String> result = new ArrayList<>(lines.size() + 8);
    BlockTracker bt = new BlockTracker();

    for (int i = 0; i < lines.size(); i++) {
      String line = lines.get(i);
      if (bt.isOpen()) {
        result.add(line);
        bt.tryClose(line);
        continue;
      }
      Integer setextLevel = setextLevel(i);
      if (setextLevel != null) {
        appendSetextHeading(result, i, setextLevel == 0);
        i++;
      } else if (BlockDelimiter.isBlockDelimiter(line)) {
        result.add(line);
        bt.open(line);
      } else if (SectionHeadingMatcher.createSectionHeadingMatcher(line).matches()) {
        appendAtxHeading(result, i);
      } else {
        result.add(line);
      }
    }
    lines.clear();
    lines.addAll(result);
  }

  private @Nullable Integer setextLevel(int index) {
    return index + 1 < lines.size()
        ? SetextUnderlineDetector.detectSetextUnderline(lines.get(index), lines.get(index + 1))
        : null;
  }

  private void appendSetextHeading(List<String> result, int index, boolean documentTitle) {
    if (!documentTitle) {
      separateFromPreviousLine(result);
    }
    result.add(lines.get(index));
    result.add(lines.get(index + 1));
    if (!documentTitle) {
      separateFromNextLine(result, index + 2);
    }
  }

  private void appendAtxHeading(List<String> result, int index) {
    String line = lines.get(index);
    boolean documentTitle = result.isEmpty() && line.startsWith("= ");
    if (!documentTitle) {
      separateFromPreviousLine(result);
    }
    result.add(line);
    if (!documentTitle) {
      separateFromNextLine(result, index + 1);
    }
  }

  private static void separateFromPreviousLine(List<String> result) {
    if (!result.isEmpty() && !result.get(result.size() - 1).isEmpty()) {
      result.add("");
    }
  }

  private void separateFromNextLine(Collection<String> result, int next) {
    if (next < lines.size() && !lines.get(next).isEmpty()) {
      result.add("");
    }
  }
}
