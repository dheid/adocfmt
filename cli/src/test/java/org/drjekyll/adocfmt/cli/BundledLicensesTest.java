package org.drjekyll.adocfmt.cli;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import com.ibm.icu.util.VersionInfo;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

/** The license files that the shaded jar carries in {@code META-INF/}. */
class BundledLicensesTest {

  @Test
  void carriesTheLicenseOfTheProject() throws IOException, URISyntaxException {
    assertThat(bundledFile("LICENSE")).contains("Apache License", "Version 2.0, January 2004");
  }

  @Test
  void namesTheShadedVersionOfPicocli() throws IOException, URISyntaxException {
    assertThat(bundledFile("THIRD-PARTY-NOTICES")).contains("picocli " + CommandLine.VERSION);
  }

  @Test
  void namesTheShadedVersionOfIcu4j() throws IOException, URISyntaxException {
    String version = VersionInfo.ICU_VERSION.getMajor() + "." + VersionInfo.ICU_VERSION.getMinor();

    assertThat(bundledFile("THIRD-PARTY-NOTICES"))
        .contains("ICU4J " + version, "UNICODE LICENSE V3");
  }

  /**
   * Read next to the classes of the CLI, because other jars have a {@code META-INF/LICENSE} too.
   */
  private static String bundledFile(String name) throws IOException, URISyntaxException {
    Path classes =
        Path.of(
            AsciidocFormatterCli.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    return Files.readString(classes.resolve("META-INF").resolve(name), UTF_8);
  }
}
