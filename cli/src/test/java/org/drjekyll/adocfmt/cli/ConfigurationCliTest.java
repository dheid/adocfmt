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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The acceptance criteria of configuration files, run through the command line. */
class ConfigurationCliTest {

  private static final String UNFORMATTED = "== the title\n";

  private static final String TITLE_CASED = "== The Title\n";

  private static final String TABLE = "|===\n|Name |Description\n\n|a |a long cell\n|b |b\n|===\n";

  @TempDir private Path tempDir;

  private Path project;

  private Path document;

  @BeforeEach
  void createProject() throws IOException {
    project = Files.createDirectories(tempDir.resolve("project"));
    document = Files.writeString(project.resolve("doc.adoc"), UNFORMATTED);
  }

  @Test
  void projectFileInTheWorkingDirectorySetsAnOption() throws IOException {
    write(project.resolve(".adocfmt.properties"), "title-case = true\n");

    assertThat(formatted(project)).isEqualTo(TITLE_CASED);
  }

  @Test
  void projectFileInAParentDirectorySetsAnOption() throws IOException {
    write(project.resolve(".adocfmt.properties"), "title-case = true\n");

    assertThat(formatted(Files.createDirectories(project.resolve("docs")))).isEqualTo(TITLE_CASED);
  }

  @Test
  void commandLineOverridesTheProjectFile() throws IOException {
    write(project.resolve(".adocfmt.properties"), "title-case = true\n");

    assertThat(formatted(project, "--no-title-case")).isEqualTo(UNFORMATTED);
  }

  @Test
  void projectFileOverridesTheUserFile() throws IOException {
    write(userFile(), "title-case = true\n");
    write(project.resolve(".adocfmt.properties"), "title-case = false\n");

    assertThat(formatted(project)).isEqualTo(UNFORMATTED);
  }

  @Test
  void userFileSetsAnOptionThatTheProjectFileLeavesOut() throws IOException {
    write(userFile(), "title-case = true\n");
    write(project.resolve(".adocfmt.properties"), "format-tables = true\n");

    assertThat(formatted(project)).isEqualTo(TITLE_CASED);
  }

  @Test
  void systemFileSetsAnOption() throws IOException {
    write(systemFile(), "title-case = true\n");

    assertThat(formatted(project)).isEqualTo(TITLE_CASED);
  }

  @Test
  void userFileOverridesTheSystemFile() throws IOException {
    write(systemFile(), "title-case = true\n");
    write(userFile(), "title-case = false\n");

    assertThat(formatted(project)).isEqualTo(UNFORMATTED);
  }

  @Test
  void configOptionReadsOnlyTheGivenFile() throws IOException {
    write(project.resolve(".adocfmt.properties"), "title-case = false\n");
    Path other = write(tempDir.resolve("other.properties"), "title-case = true\n");

    assertThat(formatted(project, "--config=" + other)).isEqualTo(TITLE_CASED);
  }

  @Test
  void noConfigOptionReadsNoFile() throws IOException {
    write(project.resolve(".adocfmt.properties"), "title-case = true\n");

    assertThat(formatted(project, "--no-config")).isEqualTo(UNFORMATTED);
  }

  @Test
  void emptyProjectFileKeepsTheDefaults() throws IOException {
    write(project.resolve(".adocfmt.properties"), "");

    assertThat(formatted(project)).isEqualTo(UNFORMATTED);
  }

  @Test
  void enumAndWidthValuesFormatLikeTheSameCommandLineOptions() throws IOException {
    Files.writeString(document, TABLE);
    String fromCommandLine =
        formatted(
            project,
            "--table-layout=EXPANDED",
            "--table-max-line-width=1",
            "--table-blank-lines=NONE");
    Files.writeString(document, TABLE);
    write(
        project.resolve(".adocfmt.properties"),
        "table-layout = EXPANDED\ntable-max-line-width = 1\ntable-blank-lines = NONE\n");

    assertThat(formatted(project)).isEqualTo(fromCommandLine);
  }

  @Test
  void enumAndWidthValuesChangeTheDefaultFormatting() throws IOException {
    Files.writeString(document, TABLE);
    String withDefaults = formatted(project);
    Files.writeString(document, TABLE);
    write(
        project.resolve(".adocfmt.properties"),
        "table-layout = EXPANDED\ntable-max-line-width = 1\ntable-blank-lines = NONE\n");

    assertThat(formatted(project)).isNotEqualTo(withDefaults);
  }

  @Test
  void booleanValuesIgnoreCaseAndSurroundingBlanks() throws IOException {
    write(project.resolve(".adocfmt.properties"), "title-case =   TRUE   \n");

    assertThat(formatted(project)).isEqualTo(TITLE_CASED);
  }

  @Test
  void missingConfigFileIsAnError() {
    Path missing = tempDir.resolve("missing.properties");

    assertThat(failure(project, "--config=" + missing))
        .isEqualTo("adocfmt: " + missing + ": No such file or directory\n");
  }

  @Test
  void unreadableConfigFileIsAnError() {
    assertThat(failure(project, "--config=" + tempDir))
        .startsWith("adocfmt: " + tempDir + ": cannot read: ");
  }

  @Test
  void configFileThatIsNotUtf8IsAnError() throws IOException {
    Path latin1 = tempDir.resolve("latin1.properties");
    Files.write(latin1, new byte[] {'#', ' ', (byte) 0xE9, '\n'});

    assertThat(failure(project, "--config=" + latin1))
        .isEqualTo("adocfmt: " + latin1 + ": cannot read: not valid UTF-8\n");
  }

  @Test
  void malformedEscapeIsAnError() throws IOException {
    Path file = write(project.resolve(".adocfmt.properties"), "title-case = \\u00\n");

    assertThat(failure(project)).isEqualTo("adocfmt: " + file + ": malformed \\uxxxx encoding\n");
  }

  @Test
  void configAndNoConfigExcludeEachOther() {
    assertThat(execute(project, "--config=x.properties", "--no-config", document.toString()))
        .isEqualTo(2);
  }

  @Test
  void unknownKeyIsAnError() throws IOException {
    Path file = write(project.resolve(".adocfmt.properties"), "unknown-key = 1\n");

    assertThat(failure(project)).isEqualTo("adocfmt: " + file + ": unknown option 'unknown-key'\n");
  }

  @Test
  void optionThatIsNoFormattingOptionIsUnknown() throws IOException {
    Path file = write(project.resolve(".adocfmt.properties"), "write = true\n");

    assertThat(failure(project)).isEqualTo("adocfmt: " + file + ": unknown option 'write'\n");
  }

  @Test
  void invalidBooleanIsAnError() throws IOException {
    Path file = write(project.resolve(".adocfmt.properties"), "title-case = yes\n");

    assertThat(failure(project))
        .isEqualTo(
            "adocfmt: "
                + file
                + ": invalid value for 'title-case': 'yes' (expected true or false)\n");
  }

  @Test
  void invalidEnumValueIsAnError() throws IOException {
    Path file = write(project.resolve(".adocfmt.properties"), "table-layout = WIDE\n");

    assertThat(failure(project))
        .isEqualTo(
            "adocfmt: "
                + file
                + ": invalid value for 'table-layout': 'WIDE'"
                + " (expected AUTO, EXPANDED, PRESERVE)\n");
  }

  @Test
  void widthOutOfRangeIsAnError() throws IOException {
    Path file = write(project.resolve(".adocfmt.properties"), "table-max-line-width = 0\n");

    assertThat(failure(project))
        .isEqualTo(
            "adocfmt: "
                + file
                + ": invalid value for 'table-max-line-width': '0'"
                + " (expected an integer from 1 to 2147483647)\n");
  }

  @Test
  void widthThatIsNoNumberIsAnError() throws IOException {
    Path file = write(project.resolve(".adocfmt.properties"), "table-max-line-width = wide\n");

    assertThat(failure(project))
        .isEqualTo(
            "adocfmt: "
                + file
                + ": invalid value for 'table-max-line-width': 'wide'"
                + " (expected an integer from 1 to 2147483647)\n");
  }

  @Test
  void invalidFileLeavesTheDocumentUnwritten() throws IOException {
    write(project.resolve(".adocfmt.properties"), "title-case = true\nunknown-key = 1\n");
    failure(project);

    assertThat(Files.readString(document)).isEqualTo(UNFORMATTED);
  }

  @Test
  void debugNamesEveryFileRead() throws IOException {
    Path projectFile = write(project.resolve(".adocfmt.properties"), "");
    Path userFile = write(userFile(), "");

    assertThat(stderr(project, "--debug", "--check", document.toString()))
        .contains("adocfmt: debug: " + projectFile + ": read configuration\n")
        .contains("adocfmt: debug: " + userFile + ": read configuration\n");
  }

  @Test
  void debugSaysWhenNoFileWasRead() {
    assertThat(stderr(project, "--debug", "--check", document.toString()))
        .contains("adocfmt: debug: no configuration file\n");
  }

  @Test
  void helpReadsNoFile() throws IOException {
    write(project.resolve(".adocfmt.properties"), "unknown-key = 1\n");

    assertThat(execute(project, "--help")).isZero();
  }

  /** Formats the document in place with the working directory given and returns its content. */
  private String formatted(Path workingDirectory, String... options) throws IOException {
    List<String> args = new ArrayList<>(List.of(options));
    args.add("--write");
    args.add(document.toString());
    assertThat(execute(workingDirectory, args.toArray(String[]::new))).isZero();
    return Files.readString(document);
  }

  /** Runs the command on the document, which must fail with status 2, and returns stderr. */
  private String failure(Path workingDirectory, String... options) {
    List<String> args = new ArrayList<>(List.of(options));
    args.add("--write");
    args.add(document.toString());
    ByteArrayOutputStream err = new ByteArrayOutputStream();
    int status = captureStderr(err, () -> execute(workingDirectory, args.toArray(String[]::new)));
    assertThat(status).isEqualTo(2);
    return err.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
  }

  private String stderr(Path workingDirectory, String... args) {
    ByteArrayOutputStream err = new ByteArrayOutputStream();
    captureStderr(err, () -> execute(workingDirectory, args));
    return err.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
  }

  private int execute(Path workingDirectory, String... args) {
    ConfigurationLocations locations =
        new ConfigurationLocations(
            Map.of(
                "XDG_CONFIG_HOME", tempDir.resolve("config").toString(),
                "XDG_CONFIG_DIRS", tempDir.resolve("etc").toString()),
            workingDirectory,
            tempDir.resolve("home"));
    return AsciidocFormatterCli.run(
        new AsciidocFormatterCli(new AtomicFileWriter(), locations), args);
  }

  private Path userFile() {
    return tempDir.resolve("config/adocfmt/adocfmt.properties");
  }

  private Path systemFile() {
    return tempDir.resolve("etc/adocfmt/adocfmt.properties");
  }

  private static Path write(Path file, String content) throws IOException {
    Files.createDirectories(file.getParent());
    return Files.writeString(file, content, StandardCharsets.UTF_8);
  }

  private static int captureStderr(ByteArrayOutputStream target, IntSupplier action) {
    PrintStream original = System.err;
    System.setErr(new PrintStream(target, true, StandardCharsets.UTF_8));
    try {
      return action.getAsInt();
    } finally {
      System.setErr(original);
    }
  }
}
