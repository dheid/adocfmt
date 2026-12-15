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
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;

/** Finds the files to format. */
final class AsciidocFiles {

  private AsciidocFiles() {}

  /**
   * Replaces every directory in {@code paths} by the AsciiDoc files below it.
   *
   * @param paths the operands
   * @param failures receives one failure for every directory that cannot be walked; the other
   *     operands are expanded nevertheless
   */
  static List<Path> expand(List<Path> paths, List<FileProcessingException> failures) {
    List<Path> result = new ArrayList<>();
    for (Path path : paths) {
      if (Files.isDirectory(path)) {
        try (Stream<Path> stream = Files.walk(path)) {
          stream
              .filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
              .filter(
                  p -> hasAdocExtension(Objects.requireNonNull(p.getFileName(), "name").toString()))
              .sorted()
              .forEach(result::add);
        } catch (UncheckedIOException e) {
          failures.add(walkFailure(e, path));
        } catch (IOException e) {
          failures.add(walkFailure(e, path));
        }
      } else {
        result.add(path);
      }
    }
    return result;
  }

  /** A failure while the walk is consumed arrives wrapped; reports the I/O error inside. */
  private static FileProcessingException walkFailure(UncheckedIOException e, Path directory) {
    return walkFailure(Objects.requireNonNull(e.getCause(), "cause"), directory);
  }

  private static FileProcessingException walkFailure(IOException e, Path directory) {
    return new FileProcessingException(
        ErrorMessages.fileOf(e, directory), ErrorMessages.walkFailure(e), e);
  }

  private static boolean hasAdocExtension(String filename) {
    String lower = filename.toLowerCase(Locale.ROOT);
    return lower.endsWith(".adoc") || lower.endsWith(".asciidoc");
  }
}
