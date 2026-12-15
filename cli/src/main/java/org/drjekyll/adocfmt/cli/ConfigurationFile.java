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

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;
import java.util.SortedMap;
import java.util.TreeMap;

/** Reads the keys and values of a configuration file in the properties format, encoded as UTF-8. */
final class ConfigurationFile {

  /** The only syntax error of the properties format: a backslash and u not followed by 4 digits. */
  private static final String MALFORMED_ESCAPE = "malformed \\uxxxx encoding";

  private ConfigurationFile() {}

  /**
   * Returns the keys and values of {@code file}, without surrounding blanks, sorted by key so that
   * errors are reported in a stable order.
   *
   * @throws FileProcessingException if the file cannot be read or is malformed
   */
  static SortedMap<String, String> read(Path file) throws FileProcessingException {
    ResourceBundle properties = parse(file);
    SortedMap<String, String> values = new TreeMap<>();
    for (String key : properties.keySet()) {
      values.put(key, properties.getString(key).strip());
    }
    return values;
  }

  /** Parses the file with the parser of {@link java.util.Properties}, which the bundle uses. */
  private static ResourceBundle parse(Path file) throws FileProcessingException {
    try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
      return new PropertyResourceBundle(reader);
    } catch (IOException e) {
      throw new FileProcessingException(file.toString(), readFailure(e), e);
    } catch (IllegalArgumentException e) {
      throw new FileProcessingException(file.toString(), MALFORMED_ESCAPE, e);
    }
  }

  private static String readFailure(IOException e) {
    if (e instanceof NoSuchFileException) {
      return ErrorMessages.NO_SUCH_FILE;
    }
    if (e instanceof CharacterCodingException) {
      return "cannot read: not valid UTF-8";
    }
    return ErrorMessages.readFailure(e);
  }
}
