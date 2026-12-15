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
import java.util.List;
import org.jspecify.annotations.Nullable;
import picocli.CommandLine.Option;

/** Which configuration files to read: {@code --config} or {@code --no-config}, never both. */
final class ConfigurationOptions {

  @Option(
      names = "--config",
      order = 19,
      paramLabel = "FILE",
      description =
          "Read the formatting options from FILE only, not from the configuration files below.")
  private @Nullable Path file;

  @Option(names = "--no-config", order = 20, description = "Read no configuration file.")
  private boolean disabled;

  /** Returns the files to read, most important first. */
  List<Path> files(ConfigurationLocations locations) {
    if (disabled) {
      return List.of();
    }
    return file == null ? locations.files() : List.of(file);
  }
}
