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
package org.drjekyll.adocfmt.cli;

import lombok.AccessLevel;
import lombok.Getter;
import picocli.CommandLine.Option;

/** What to do with the files: {@code --check} or {@code --write}, never both. */
@Getter(AccessLevel.PACKAGE)
final class ModeOptions {

  @Option(
      names = {"-c", "--check"},
      order = 1,
      description =
          "Check if files are formatted without modifying them. Print a diff and exit with 1 if any file would change.")
  private boolean check;

  @Option(
      names = {"-w", "--write"},
      order = 2,
      description = "Write formatted content back to files.")
  private boolean write;
}
