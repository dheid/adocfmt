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
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;
import picocli.CommandLine.Help.Ansi;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;

/** Fails when the CLI section of the README drifts from {@code --help} (CLI-HELP-8). */
class ReadmeSyncTest {

  private static final Pattern CODE_SPAN = Pattern.compile("`([^`]+)`");

  private static final Pattern SHOWN_DEFAULT = Pattern.compile("Default: (\\w+)");

  private static final CommandLine COMMAND_LINE = new CommandLine(new AsciidocFormatterCli());

  private static final CommandSpec COMMAND = COMMAND_LINE.getCommandSpec();

  private static String cliSection;

  @BeforeAll
  static void readReadme() throws IOException {
    String readme =
        Files.readString(Path.of("../README.md"), StandardCharsets.UTF_8).replace("\r\n", "\n");
    cliSection = between(readme, "\n### CLI\n", "\n#### Error Messages\n");
  }

  @Test
  void usageBlockShowsTheSynopsisOfTheHelp() {
    String usageBlock = between(cliSection, "```\n", "\n```");

    String help = COMMAND_LINE.getUsageMessage(Ansi.OFF).replace("\r\n", "\n");

    assertThat(help).startsWith(usageBlock + "\n");
  }

  @Test
  void optionsTableListsEveryOptionOfTheHelp() {
    List<String> helpOptions =
        COMMAND.options().stream()
            .filter(option -> !option.hidden())
            .map(option -> sorted(Arrays.asList(option.names())))
            .collect(Collectors.toList());

    assertThat(optionRows().keySet()).containsExactlyInAnyOrderElementsOf(helpOptions);
  }

  @Test
  void optionsTableShowsTheDefaultsOfTheHelp() {
    Map<String, String> helpDefaults =
        COMMAND.options().stream()
            .filter(option -> !option.hidden())
            .collect(
                Collectors.toMap(
                    option -> sorted(Arrays.asList(option.names())), ReadmeSyncTest::defaultOf));

    assertThat(optionRows()).containsExactlyInAnyOrderEntriesOf(helpDefaults);
  }

  @Test
  void exitCodeTableListsTheExitStatusesOfTheHelp() {
    List<String> documented =
        cliSection
            .substring(cliSection.indexOf("\n#### Exit Codes\n"))
            .lines()
            .filter(line -> line.startsWith("| `"))
            .map(line -> codeSpans(line.split("\\|", -1)[1]).get(0))
            .collect(Collectors.toList());

    assertThat(documented)
        .containsExactlyElementsOf(
            COMMAND.usageMessage().exitCodeList().keySet().stream()
                .map(String::trim)
                .collect(Collectors.toList()));
  }

  private static Map<String, String> optionRows() {
    return cliSection
        .lines()
        .filter(line -> line.startsWith("| `-"))
        .map(line -> line.split("\\|", -1))
        .collect(
            Collectors.toMap(
                cells -> sorted(codeSpans(cells[1])), cells -> documentedDefault(cells[2])));
  }

  private static String defaultOf(OptionSpec option) {
    Matcher shown = SHOWN_DEFAULT.matcher(String.join(" ", option.description()));
    return shown.find() ? shown.group(1).toLowerCase(Locale.ROOT) : "--";
  }

  private static String documentedDefault(String cell) {
    return cell.replace("`", "").trim().toLowerCase(Locale.ROOT);
  }

  private static List<String> codeSpans(String cell) {
    return CODE_SPAN
        .matcher(cell)
        .results()
        .map(match -> match.group(1))
        .collect(Collectors.toList());
  }

  private static String sorted(List<String> names) {
    return names.stream().sorted().collect(Collectors.joining(", "));
  }

  private static String between(String text, String start, String end) {
    int from = text.indexOf(start);
    assertThat(from).as("README marker %s", start.trim()).isNotNegative();
    int to = text.indexOf(end, from + start.length());
    assertThat(to).as("README marker %s", end.trim()).isNotNegative();
    return text.substring(from + start.length(), to);
  }
}
