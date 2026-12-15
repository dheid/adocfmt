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

import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;
import picocli.CommandLine.ParseResult;

/**
 * Sets the formatting options that configuration files set and the command line does not.
 *
 * <p>A key is the long name of a formatting option without {@code --}. The files are merged per
 * key: the value of the most important file that sets a key wins (CLI-XDG-1, CLI-XDG-3).
 */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class ConfiguredOptions {

  private static final String LONG_PREFIX = "--";

  /** {@code true} or {@code false}, ignoring the case of ASCII letters only. */
  private static final Pattern BOOLEAN = Pattern.compile("(?i)true|false");

  private final CommandSpec spec;

  private final Diagnostics diagnostics;

  /**
   * Reads {@code files} and sets the options they set, unless given on the command line.
   *
   * @param files the configuration files, most important first
   * @throws FileProcessingException if a file cannot be read or holds an unknown key or an invalid
   *     value; then no option has been changed
   */
  void apply(List<Path> files) throws FileProcessingException {
    if (files.isEmpty()) {
      diagnostics.noConfiguration();
    }
    Map<String, Object> values = new LinkedHashMap<>();
    for (Path file : files) {
      for (Map.Entry<String, String> entry : ConfigurationFile.read(file).entrySet()) {
        OptionSpec option = formattingOption(file, entry.getKey());
        values.putIfAbsent(option.longestName(), value(file, option, entry.getValue()));
      }
      diagnostics.readConfiguration(file);
    }
    ParseResult parsed = spec.commandLine().getParseResult();
    values.forEach((name, value) -> {
      if (!parsed.hasMatchedOption(name)) {
        spec.findOption(name).setValue(value);
      }
    });
  }

  /** Returns the formatting option named {@code key}: one of the mixins, not a mode or help. */
  private OptionSpec formattingOption(Path file, String key) throws FileProcessingException {
    return spec.mixins().values().stream()
        .flatMap(mixin -> mixin.options().stream())
        .filter(option -> option.longestName().equals(LONG_PREFIX + key))
        .findFirst()
        .orElseThrow(
            () -> new FileProcessingException(file.toString(), "unknown option '" + key + "'"));
  }

  private static Object value(Path file, OptionSpec option, String text)
      throws FileProcessingException {
    Class<?> type = option.type();
    if (type == boolean.class) {
      if (BOOLEAN.matcher(text).matches()) {
        return Boolean.valueOf(text);
      }
      throw invalid(file, option, text, "true or false");
    }
    if (type.isEnum()) {
      return Arrays.stream(type.getEnumConstants())
          .filter(constant -> ((Enum<?>) constant).name().equals(text))
          .findFirst()
          .orElseThrow(() ->
              invalid(
                  file,
                  option,
                  text,
                  Arrays.stream(type.getEnumConstants())
                      .map(constant -> ((Enum<?>) constant).name())
                      .collect(Collectors.joining(", "))));
    }
    // The only option declared as text is --table-max-line-width (see TableOptions).
    if (isPositiveInt(text)) {
      return text;
    }
    throw invalid(file, option, text, "an integer from 1 to " + Integer.MAX_VALUE);
  }

  private static boolean isPositiveInt(String text) {
    try {
      return Integer.parseInt(text) >= 1;
    } catch (NumberFormatException e) {
      return false;
    }
  }

  private static FileProcessingException invalid(
      Path file, OptionSpec option, String text, String expected) {
    return new FileProcessingException(
        file.toString(),
        "invalid value for '"
            + option.longestName().substring(LONG_PREFIX.length())
            + "': '"
            + text
            + "' (expected "
            + expected
            + ")");
  }
}
