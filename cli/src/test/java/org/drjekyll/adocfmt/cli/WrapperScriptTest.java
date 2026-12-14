package org.drjekyll.adocfmt.cli;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

/** Runs {@code pre-commit/adocfmt.sh} with fake {@code curl}, {@code wget} and {@code java}. */
@DisabledOnOs(OS.WINDOWS)
class WrapperScriptTest {

  private static final Path SCRIPT = Path.of("../pre-commit/adocfmt.sh").toAbsolutePath();

  private static final String FAKE_DOWNLOADER =
      """
      #!/bin/sh
      cp "$REMOTE/${4##*/}" "$3" || exit 22
      """;

  @TempDir private Path dir;
  private Path bin;
  private Path remote;
  private Path home;

  @BeforeEach
  void setUp() throws Exception {
    bin = Files.createDirectory(dir.resolve("bin"));
    remote = Files.createDirectory(dir.resolve("remote"));
    home = Files.createDirectory(dir.resolve("home"));
    for (String tool : List.of("awk", "cp", "mkdir", "mktemp", "mv", "rm")) {
      link(tool);
    }
    if (!link("sha256sum")) {
      link("shasum");
    }
    fake("curl", FAKE_DOWNLOADER);
    fake("java", "#!/bin/sh\necho \"java $*\"\nexit \"${JAVA_EXIT:-0}\"\n");
    Files.writeString(remote.resolve("adocfmt.jar"), "jar");
    publishChecksum(sha256("jar"));
  }

  @Test
  void downloadsVerifiesAndRunsTheJar() throws Exception {
    ScriptResult result = run(Map.of("JAVA_EXIT", "1"), "--check", "a b.adoc");

    Path jar = cachedJar(home.resolve(".cache"));
    assertThat(result.status()).isEqualTo(1);
    assertThat(result.stdout()).isEqualTo("java -jar " + jar + " --check a b.adoc\n");
    assertThat(result.stderr())
        .isEqualTo(
            "adocfmt: downloading adocfmt 1.2.3 from "
                + "https://github.com/dheid/adocfmt/releases/download/v1.2.3/adocfmt.jar\n");
    assertThat(jar).hasContent("jar");
    assertThat(filesIn(Objects.requireNonNull(jar.getParent(), "parent"))).containsExactly(jar);
  }

  @Test
  void usesWgetWithoutCurl() throws Exception {
    Files.delete(bin.resolve("curl"));
    fake("wget", FAKE_DOWNLOADER);

    assertThat(run(Map.of()).status()).isZero();
    assertThat(cachedJar(home.resolve(".cache"))).hasContent("jar");
  }

  @Test
  void usesTheCachedJarWithoutDownloading() throws Exception {
    run(Map.of());
    Files.delete(bin.resolve("curl"));

    ScriptResult result = run(Map.of());

    assertThat(result.status()).isZero();
    assertThat(result.stderr()).isEmpty();
  }

  @Test
  void rejectsWrongChecksum() throws Exception {
    publishChecksum(sha256("something else"));

    assertFailure(run(Map.of()), "adocfmt: checksum mismatch for adocfmt.jar 1.2.3");
  }

  @Test
  void rejectsChecksumFileWithoutTheJar() throws Exception {
    Files.writeString(remote.resolve("checksums.txt"), sha256("jar") + "  adocfmt.exe\n");

    assertFailure(run(Map.of()), "adocfmt: no checksum for adocfmt.jar in checksums.txt");
  }

  @Test
  void rejectsFailedJarDownload() throws Exception {
    fake("curl", "#!/bin/sh\necho partial > \"$3\"\nexit 18\n");

    assertFailure(run(Map.of()), "adocfmt: download failed: https://");
  }

  @Test
  void rejectsMissingChecksumFile() throws Exception {
    Files.delete(remote.resolve("checksums.txt"));

    assertFailure(run(Map.of()), "adocfmt: download failed: https://");
  }

  @Test
  void rejectsMissingDownloader() throws Exception {
    Files.delete(bin.resolve("curl"));

    assertFailure(run(Map.of()), "adocfmt: neither curl nor wget found");
  }

  @Test
  void rejectsMissingChecksumTool() throws Exception {
    Files.deleteIfExists(bin.resolve("sha256sum"));
    Files.deleteIfExists(bin.resolve("shasum"));

    assertFailure(run(Map.of()), "adocfmt: neither sha256sum nor shasum found");
  }

  @Test
  void rejectsMissingJava() throws Exception {
    Files.delete(bin.resolve("java"));

    ScriptResult result = run(Map.of("ADOCFMT_JAR", "my.jar"));

    assertThat(result.status()).isEqualTo(2);
    assertThat(result.stderr())
        .isEqualTo("adocfmt: java not found on PATH; install Java 17 or later\n");
  }

  @Test
  void rejectsUnusableCacheDirectory() throws Exception {
    Path file = Files.writeString(dir.resolve("file"), "");

    ScriptResult result = run(Map.of("XDG_CACHE_HOME", file.toString()));

    assertThat(result.status()).isEqualTo(2);
    assertThat(result.stderr()).contains("adocfmt: cannot create cache directory");
  }

  @Test
  void runsTheJarFromAdocfmtJarWithoutDownloading() throws Exception {
    ScriptResult result = run(Map.of("ADOCFMT_JAR", "my.jar"));

    assertThat(result.stdout()).isEqualTo("java -jar my.jar\n");
    assertThat(result.stderr()).isEmpty();
    assertThat(home).isEmptyDirectory();
  }

  @Test
  void createsCacheDirectoriesPrivately() throws Exception {
    Path cache = dir.resolve("xdg");

    run(Map.of("XDG_CACHE_HOME", cache.toString()));

    assertThat(cachedJar(cache)).exists();
    assertThat(permissions(cache)).isEqualTo("rwx------");
    assertThat(permissions(cache.resolve("adocfmt"))).isEqualTo("rwx------");
  }

  @Test
  void keepsPermissionsOfExistingDirectories() throws Exception {
    Path cache = Files.createDirectory(dir.resolve("xdg"));
    Files.setPosixFilePermissions(cache, PosixFilePermissions.fromString("rwxr-xr-x"));

    run(Map.of("XDG_CACHE_HOME", cache.toString()));

    assertThat(permissions(cache)).isEqualTo("rwxr-xr-x");
  }

  @Test
  void ignoresRelativeCacheHome() throws Exception {
    run(Map.of("XDG_CACHE_HOME", "relative"));

    assertThat(cachedJar(home.resolve(".cache"))).exists();
    assertThat(dir.resolve("relative")).doesNotExist();
  }

  private void assertFailure(ScriptResult result, String message) throws IOException {
    assertThat(result.status()).isEqualTo(2);
    assertThat(result.stdout()).isEmpty();
    assertThat(result.stderr()).contains(message);
    Path cache = home.resolve(".cache/adocfmt");
    if (Files.exists(cache)) {
      assertThat(filesIn(cache)).isEmpty();
    }
  }

  private ScriptResult run(Map<String, String> environment, String... args)
      throws IOException, InterruptedException {
    Path stdout = dir.resolve("stdout");
    Path stderr = dir.resolve("stderr");
    ProcessBuilder builder =
        new ProcessBuilder(
                Stream.concat(Stream.of("/bin/sh", SCRIPT.toString()), Stream.of(args)).toList())
            .directory(dir.toFile())
            .redirectOutput(stdout.toFile())
            .redirectError(stderr.toFile());
    builder.environment().clear();
    builder.environment().put("PATH", bin.toString());
    builder.environment().put("HOME", home.toString());
    builder.environment().put("REMOTE", remote.toString());
    builder.environment().put("ADOCFMT_VERSION", "1.2.3");
    builder.environment().putAll(environment);
    Process process = builder.start();
    assertThat(process.waitFor(30, TimeUnit.SECONDS)).isTrue();
    return new ScriptResult(
        process.exitValue(), Files.readString(stdout), Files.readString(stderr));
  }

  private boolean link(String tool) throws IOException {
    for (Path candidate : List.of(Path.of("/bin", tool), Path.of("/usr/bin", tool))) {
      if (Files.isExecutable(candidate)) {
        Files.createSymbolicLink(bin.resolve(tool), candidate);
        return true;
      }
    }
    return false;
  }

  private void fake(String name, String content) throws IOException {
    Path file = Files.writeString(bin.resolve(name), content);
    Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rwx------"));
  }

  private void publishChecksum(String hash) throws IOException {
    Files.writeString(remote.resolve("checksums.txt"), hash + "  cli/target/adocfmt.jar\n");
  }

  private static String sha256(String content) throws NoSuchAlgorithmException {
    return HexFormat.of()
        .formatHex(MessageDigest.getInstance("SHA-256").digest(content.getBytes(UTF_8)));
  }

  private static Path cachedJar(Path cacheHome) {
    return cacheHome.resolve("adocfmt/adocfmt-1.2.3.jar");
  }

  private static String permissions(Path path) throws IOException {
    return PosixFilePermissions.toString(Files.getPosixFilePermissions(path));
  }

  private static List<Path> filesIn(Path directory) throws IOException {
    try (Stream<Path> files = Files.list(directory)) {
      return files.toList();
    }
  }
}
