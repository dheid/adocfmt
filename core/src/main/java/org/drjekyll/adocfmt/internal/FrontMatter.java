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

import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Detects a front matter block at the start of a document, as used by Jekyll, Antora extensions and
 * any tool that sets the {@code skip-front-matter} attribute.
 *
 * <p>A front matter block starts with a first line that is exactly {@code ---} and ends with the
 * next line that is exactly {@code ---}. Without a closing line there is no front matter.
 */
@UtilityClass
public class FrontMatter {

  private static final String DELIMITER = "---";

  /**
   * Returns the number of lines of the front matter block at the start of {@code lines}, both
   * delimiter lines included, or 0 if the document has no front matter.
   *
   * @param lines the lines of the document
   * @return the length of the front matter block in lines
   */
  public int length(List<String> lines) {
    if (lines.isEmpty() || !DELIMITER.equals(lines.get(0))) {
      return 0;
    }
    for (int i = 1; i < lines.size(); i++) {
      if (DELIMITER.equals(lines.get(i))) {
        return i + 1;
      }
    }
    return 0;
  }
}
