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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigurationLocationsTest {

  private static final String USER_AND_SYSTEM_FILE = "adocfmt/adocfmt.properties";

  @TempDir private Path tempDir;

  @Test
  void findsTheProjectFileInTheWorkingDirectory() throws IOException {
    Path workingDirectory = directory("project");
    Path projectFile = touch(workingDirectory.resolve(".adocfmt.properties"));

    assertThat(locations(Map.of(), workingDirectory).files()).containsExactly(projectFile);
  }

  @Test
  void findsTheProjectFileInAParentOfTheWorkingDirectory() throws IOException {
    Path projectFile = touch(directory("project").resolve(".adocfmt.properties"));

    assertThat(locations(Map.of(), directory("project/docs/guide")).files())
        .containsExactly(projectFile);
  }

  @Test
  void takesOnlyTheNearestProjectFile() throws IOException {
    touch(directory("project").resolve(".adocfmt.properties"));
    Path nearest = touch(directory("project/docs").resolve(".adocfmt.properties"));

    assertThat(locations(Map.of(), directory("project/docs")).files()).containsExactly(nearest);
  }

  @Test
  void ignoresADirectoryNamedLikeTheProjectFile() throws IOException {
    directory("project/.adocfmt.properties");

    assertThat(locations(Map.of(), directory("project")).files()).isEmpty();
  }

  @Test
  void findsTheUserFileBelowXdgConfigHome() throws IOException {
    Path userFile = touch(directory("config").resolve(USER_AND_SYSTEM_FILE));

    assertThat(locations(Map.of("XDG_CONFIG_HOME", tempDir.resolve("config").toString())).files())
        .containsExactly(userFile);
  }

  @Test
  void findsTheUserFileBelowDotConfigInTheHomeDirectoryWithoutXdgConfigHome() throws IOException {
    Path userFile = touch(directory("home/.config").resolve(USER_AND_SYSTEM_FILE));

    assertThat(locations(Map.of()).files()).containsExactly(userFile);
  }

  @Test
  void treatsARelativeXdgConfigHomeAsUnset() throws IOException {
    Path userFile = touch(directory("home/.config").resolve(USER_AND_SYSTEM_FILE));

    assertThat(locations(Map.of("XDG_CONFIG_HOME", "config")).files()).containsExactly(userFile);
  }

  @Test
  void treatsAnEmptyXdgConfigHomeAsUnset() throws IOException {
    Path userFile = touch(directory("home/.config").resolve(USER_AND_SYSTEM_FILE));

    assertThat(locations(Map.of("XDG_CONFIG_HOME", "")).files()).containsExactly(userFile);
  }

  @Test
  void treatsAnXdgConfigHomeThatIsNoPathAsUnset() throws IOException {
    Path userFile = touch(directory("home/.config").resolve(USER_AND_SYSTEM_FILE));

    assertThat(locations(Map.of("XDG_CONFIG_HOME", "/con\0fig")).files()).containsExactly(userFile);
  }

  @Test
  void takesTheSystemFileOfTheFirstXdgConfigDirThatHasOne() throws IOException {
    directory("first");
    Path second = touch(directory("second").resolve(USER_AND_SYSTEM_FILE));
    touch(directory("third").resolve(USER_AND_SYSTEM_FILE));
    String dirs =
        String.join(
            File.pathSeparator,
            tempDir.resolve("first").toString(),
            tempDir.resolve("second").toString(),
            tempDir.resolve("third").toString());

    assertThat(new ConfigurationLocations(Map.of("XDG_CONFIG_DIRS", dirs), tempDir, home()).files())
        .containsExactly(second);
  }

  @Test
  void skipsRelativeAndEmptyEntriesOfXdgConfigDirs() throws IOException {
    Path absolute = directory("etc");
    String dirs = String.join(File.pathSeparator, "relative", "", absolute.toString());

    assertThat(
            new ConfigurationLocations(Map.of("XDG_CONFIG_DIRS", dirs), tempDir, home())
                .systemDirectories())
        .containsExactly(absolute);
  }

  @Test
  void searchesEtcXdgWithoutXdgConfigDirs() {
    assertThat(new ConfigurationLocations(Map.of(), tempDir, home()).systemDirectories())
        .containsExactly(Path.of("/etc/xdg"));
  }

  @Test
  void listsTheProjectFileBeforeTheUserFileBeforeTheSystemFile() throws IOException {
    Path projectFile = touch(directory("project").resolve(".adocfmt.properties"));
    Path userFile = touch(directory("home/.config").resolve(USER_AND_SYSTEM_FILE));
    Path systemFile = touch(directory("etc").resolve(USER_AND_SYSTEM_FILE));

    assertThat(locations(Map.of(), directory("project")).files())
        .containsExactly(projectFile, userFile, systemFile);
  }

  private ConfigurationLocations locations(Map<String, String> environment) throws IOException {
    return locations(environment, directory("elsewhere"));
  }

  /**
   * The system directory is always a directory of the test, never the {@code /etc/xdg} of the
   * machine.
   */
  private ConfigurationLocations locations(Map<String, String> environment, Path workingDirectory)
      throws IOException {
    Map<String, String> variables = new HashMap<>(environment);
    variables.putIfAbsent("XDG_CONFIG_DIRS", directory("etc").toString());
    return new ConfigurationLocations(variables, workingDirectory, home());
  }

  private Path home() {
    return tempDir.resolve("home");
  }

  private Path directory(String path) throws IOException {
    return Files.createDirectories(tempDir.resolve(path));
  }

  private static Path touch(Path file) throws IOException {
    Files.createDirectories(file.getParent());
    return Files.writeString(file, "");
  }
}
