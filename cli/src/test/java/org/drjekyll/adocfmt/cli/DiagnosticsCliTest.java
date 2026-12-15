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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DiagnosticsCliTest {

  private static final String REPORT_LINE =
      "adocfmt: please report this at https://github.com/dheid/adocfmt/issues\n";

  private static final String MIXED = "== Title\r\n\nText\n";

  private static final String LINE_ENDING_HINT =
      "adocfmt: hint: convert all line endings to either LF or CRLF\n";

  @TempDir private Path tempDir;

  @Test
  void unexpectedExceptionIsReportedInTwoLines() {
    String stderr = stderrOf(failingWith(new IllegalStateException("boom")));
    assertThat(stderr)
        .isEqualTo("adocfmt: internal error: IllegalStateException: boom\n" + REPORT_LINE);
  }

  @Test
  void jvmErrorIsReportedInTwoLines() {
    AsciidocFormatterCli failing =
        new AsciidocFormatterCli() {
          @Override
          public Integer call() {
            throw new StackOverflowError("deep");
          }
        };
    assertThat(stderrOf(failing))
        .isEqualTo("adocfmt: internal error: StackOverflowError: deep\n" + REPORT_LINE);
  }

  @Test
  void internalErrorWithoutMessageNamesOnlyTheType() {
    String stderr = stderrOf(failingWith(new IllegalStateException()));
    assertThat(stderr).isEqualTo("adocfmt: internal error: IllegalStateException\n" + REPORT_LINE);
  }

  @Test
  void internalErrorMessageStaysOnOneLine() {
    String stderr = stderrOf(failingWith(new IllegalStateException("a\nb")));
    assertThat(stderr).startsWith("adocfmt: internal error: IllegalStateException: a b\n");
  }

  @Test
  void debugAddsTheStackTraceOfAnInternalError() {
    String stderr = stderrOf(failingWith(new IllegalStateException("boom")), "--debug");
    assertThat(stderr)
        .contains(REPORT_LINE)
        .contains("java.lang.IllegalStateException: boom")
        .contains("\tat ");
  }

  @Test
  void mixedLineEndingsGetAHint() throws IOException {
    Path file = write("mixed.adoc", MIXED);
    String stderr = stderrOf(new AsciidocFormatterCli(), file.toString());
    assertThat(stderr).isEqualTo("adocfmt: " + file + ": mixed line endings\n" + LINE_ENDING_HINT);
  }

  @Test
  void mixedLineEndingsOnStandardInputGetAHint() {
    InputStream original = System.in;
    System.setIn(new ByteArrayInputStream(MIXED.getBytes(StandardCharsets.UTF_8)));
    try {
      assertThat(stderrOf(new AsciidocFormatterCli()))
          .isEqualTo("adocfmt: (standard input): mixed line endings\n" + LINE_ENDING_HINT);
    } finally {
      System.setIn(original);
    }
  }

  @Test
  void debugAddsTheCauseOfAnExpectedError() throws IOException {
    Path file = write("mixed.adoc", MIXED);
    String stderr = stderrOf(new AsciidocFormatterCli(), "-d", file.toString());
    assertThat(stderr).contains(LINE_ENDING_HINT + "org.drjekyll.adocfmt.Unsupported");
  }

  @Test
  void debugPrintsTheDetectedCharsetOfEachFile() throws IOException {
    Path file = write("test.adoc", "== Title\n\nGrüße aus Köln, schöne Grüße.\n");
    String stderr =
        stderrOf(new AsciidocFormatterCli(), "--debug", "--no-config", "--check", file.toString());
    assertThat(stderr)
        .isEqualTo(
            "adocfmt: debug: no configuration file\n"
                + "adocfmt: debug: "
                + file
                + ": detected charset UTF-8\n");
  }

  private static AsciidocFormatterCli failingWith(RuntimeException failure) {
    return new AsciidocFormatterCli() {
      @Override
      public Integer call() {
        throw failure;
      }
    };
  }

  private Path write(String name, String content) throws IOException {
    return Files.writeString(tempDir.resolve(name), content);
  }

  private static String stderrOf(AsciidocFormatterCli cli, String... args) {
    ByteArrayOutputStream captured = new ByteArrayOutputStream();
    PrintStream original = System.err;
    System.setErr(new PrintStream(captured, true, StandardCharsets.UTF_8));
    try {
      AsciidocFormatterCli.run(cli, args);
    } finally {
      System.setErr(original);
    }
    return captured.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
  }
}
