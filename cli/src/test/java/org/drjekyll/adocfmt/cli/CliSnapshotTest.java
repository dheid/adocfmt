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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Compares exit status, stdout and stderr of the CLI with committed snapshots, so that a dependency
 * update (for example of picocli) cannot change the command line interface unnoticed.
 *
 * <p>After an intended change, rewrite the snapshots with {@code ./mvnw verify
 * -Dadocfmt.updateSnapshots=true} and review the diff.
 */
class CliSnapshotTest {

  private static final Path SNAPSHOTS = Path.of("src/test/resources/snapshots");

  private static final Map<String, String> ORIGINAL_PROPERTIES = new HashMap<>();

  // Color and line width must not depend on the terminal or the environment of the build.
  @BeforeAll
  static void fixOutputSettings() {
    setProperty("picocli.ansi", "false");
    setProperty("picocli.usage.width", "80");
  }

  @AfterAll
  static void restoreOutputSettings() {
    ORIGINAL_PROPERTIES.forEach((name, value) -> {
      if (value == null) {
        System.clearProperty(name);
      } else {
        System.setProperty(name, value);
      }
    });
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      value = {
        "help                  | --help",
        "version               | --version",
        "unknown-option        | --no-such-option",
        "missing-option-value  | --table-layout",
        "invalid-option-value  | --table-layout=WRONG",
        "width-not-a-number    | --table-max-line-width=wide",
        "width-out-of-range    | --table-max-line-width=0",
        "missing-file          | missing.adoc",
      })
  void matchesSnapshot(String name, String argument) throws IOException {
    String actual = execute(argument);
    Path snapshot = SNAPSHOTS.resolve(name + ".txt");
    if (Boolean.getBoolean("adocfmt.updateSnapshots")) {
      Files.writeString(snapshot, actual);
    }
    assertThat(actual).isEqualTo(Files.readString(snapshot).replace("\r\n", "\n"));
  }

  private static String execute(String argument) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ByteArrayOutputStream err = new ByteArrayOutputStream();
    PrintStream originalOut = System.out;
    PrintStream originalErr = System.err;
    System.setOut(new PrintStream(out, true, StandardCharsets.UTF_8));
    System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
    int status;
    try {
      status = AsciidocFormatterCli.run(new AsciidocFormatterCli(), argument);
    } finally {
      System.setOut(originalOut);
      System.setErr(originalErr);
    }
    // The version changes with every release, the Java runtime with every machine.
    return ("exit status: "
            + status
            + "\n--- stdout ---\n"
            + out.toString(StandardCharsets.UTF_8)
            + "--- stderr ---\n"
            + err.toString(StandardCharsets.UTF_8))
        .replace("\r\n", "\n")
        .replaceAll("(?m)^adocfmt \\d+\\.\\d+\\.\\d+(-SNAPSHOT)?$", "adocfmt <version>")
        .replaceAll("(?m)^Java .+$", "Java <runtime>");
  }

  private static void setProperty(String name, String value) {
    ORIGINAL_PROPERTIES.put(name, System.setProperty(name, value));
  }
}
