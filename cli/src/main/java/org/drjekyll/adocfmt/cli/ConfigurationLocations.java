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

import java.io.File;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Finds the configuration files of the project, the user and the system (CLI-XDG-1, CLI-XDG-2).
 *
 * @param environment the environment variables, of which {@code XDG_CONFIG_HOME} and {@code
 *     XDG_CONFIG_DIRS} are read
 * @param workingDirectory the absolute directory where the search for the project file starts
 * @param userHome the home directory of the user, for the default of {@code XDG_CONFIG_HOME}
 */
record ConfigurationLocations(
    Map<String, String> environment, Path workingDirectory, Path userHome) {

  /** The name of the project file in the working directory or one of its parents. */
  private static final String PROJECT_FILE = ".adocfmt.properties";

  /** The path of the user and system files below their configuration directory. */
  private static final Path USER_AND_SYSTEM_FILE = Path.of("adocfmt", "adocfmt.properties");

  private static final Path DEFAULT_SYSTEM_DIRECTORY = Path.of("/etc/xdg");

  private static final Pattern PATH_SEPARATOR = Pattern.compile(Pattern.quote(File.pathSeparator));

  ConfigurationLocations {
    environment = Map.copyOf(environment);
  }

  /** Returns the locations of this process: its environment, working and home directory. */
  static ConfigurationLocations ofThisProcess() {
    return new ConfigurationLocations(
        System.getenv(), Path.of("").toAbsolutePath(), Path.of(System.getProperty("user.home")));
  }

  /**
   * Returns the configuration files that exist, most important first: the project file, the user
   * file and the system file.
   */
  List<Path> files() {
    List<Path> files = new ArrayList<>();
    projectFile().ifPresent(files::add);
    regularFile(userDirectory().resolve(USER_AND_SYSTEM_FILE)).ifPresent(files::add);
    systemDirectories().stream()
        .map(directory -> directory.resolve(USER_AND_SYSTEM_FILE))
        .filter(Files::isRegularFile)
        .findFirst()
        .ifPresent(files::add);
    return files;
  }

  /** Returns the absolute directories of {@code XDG_CONFIG_DIRS}, or {@code /etc/xdg}. */
  List<Path> systemDirectories() {
    List<Path> directories =
        Stream.of(PATH_SEPARATOR.split(environment.getOrDefault("XDG_CONFIG_DIRS", "")))
            .map(ConfigurationLocations::absolutePath)
            .flatMap(Optional::stream)
            .toList();
    return directories.isEmpty() ? List.of(DEFAULT_SYSTEM_DIRECTORY) : directories;
  }

  private Optional<Path> projectFile() {
    for (Path directory = workingDirectory; directory != null; directory = directory.getParent()) {
      Optional<Path> file = regularFile(directory.resolve(PROJECT_FILE));
      if (file.isPresent()) {
        return file;
      }
    }
    return Optional.empty();
  }

  private Path userDirectory() {
    return absolutePath(environment.getOrDefault("XDG_CONFIG_HOME", ""))
        .orElseGet(() -> userHome.resolve(".config"));
  }

  /** A value that is empty, relative or no path at all counts as unset (CLI-XDG-2). */
  private static Optional<Path> absolutePath(String value) {
    try {
      return Optional.of(Path.of(value)).filter(Path::isAbsolute);
    } catch (InvalidPathException e) {
      return Optional.empty();
    }
  }

  private static Optional<Path> regularFile(Path file) {
    return Optional.of(file).filter(Files::isRegularFile);
  }
}
