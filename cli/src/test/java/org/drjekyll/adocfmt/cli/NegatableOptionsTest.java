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

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Every on/off option has a {@code --no-…} form that wins over the default (CLI-ARG-7). */
class NegatableOptionsTest {

  @TempDir private Path tempDir;

  // The input is changed by the option's default, so only the negated form leaves it untouched.
  @ParameterizedTest(name = "--no-{0}")
  @CsvSource(
      delimiter = '|',
      value = {
        "normalize-setext-headings|'Title\n=====\n'",
        "collapse-blank-lines|'a\n\n\n\nb\n'",
        "one-sentence-per-line|'One. Two.\n'",
        "normalize-block-delimiters|'-----\ncode\n-----\n'",
        "remove-trailing-header-equals|'== Title ==\n'",
        "remove-trailing-whitespace|' a \n'",
        "ensure-heading-blank-lines|'text\n== Title\ntext\n'",
        "format-tables|'|===\n|a   |b\n|cc|d\n|===\n'",
        "title-case|'== the title\n'",
        "normalize-list-bullets|'- item\n'",
        "normalize-ordered-list-markers|'1. item\n'",
        "ensure-source-delimiters|'[source]\ncode\n'",
      })
  void negatedOptionKeepsTheInputUntouched(String option, String input) throws IOException {
    Path file = tempDir.resolve("test.adoc");
    Files.writeString(file, input, StandardCharsets.UTF_8);

    int status =
        AsciidocFormatterCli.run(
            new AsciidocFormatterCli(), "--check", "--no-" + option, file.toString());

    assertThat(status).isZero();
  }

  @ParameterizedTest(name = "--no-{0} before and after another option")
  @CsvSource(
      delimiter = '|',
      value = {
        "normalize-setext-headings|'Title\n=====\n'",
        "one-sentence-per-line|'One. Two.\n'",
        "format-tables|'|===\n|a   |b\n|cc|d\n|===\n'",
      })
  void negatedOptionWinsRegardlessOfOptionOrder(String option, String input) throws IOException {
    Path file = tempDir.resolve("test.adoc");
    Files.writeString(file, input, StandardCharsets.UTF_8);

    int before =
        AsciidocFormatterCli.run(
            new AsciidocFormatterCli(),
            "--check",
            "--no-" + option,
            "--title-case",
            file.toString());
    int after =
        AsciidocFormatterCli.run(
            new AsciidocFormatterCli(),
            "--check",
            "--title-case",
            "--no-" + option,
            file.toString());

    assertThat(before + after).isZero();
  }
}
