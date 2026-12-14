package org.drjekyll.adocfmt;

import java.util.function.Consumer;
import lombok.experimental.UtilityClass;

@UtilityClass
public class AsciidocFormatterTestSupport {

  /**
   * Formats {@code input} with the customized configuration. Input without any line ending gets the
   * platform's line separator from the formatter; it is turned into {@code \n}, so that the tests
   * of the transformations expect the same text on every system.
   */
  public String apply(
      String input, Consumer<AsciidocFormatterConfig.AsciidocFormatterConfigBuilder> customizer) {
    AsciidocFormatterConfig.AsciidocFormatterConfigBuilder builder =
        AsciidocFormatterConfig.builder();
    customizer.accept(builder);
    try {
      String output = new AsciidocFormatter(builder.build()).format(input);
      boolean hasLineEnding = input.indexOf('\n') >= 0 || input.indexOf('\r') >= 0;
      return hasLineEnding ? output : output.replace(System.lineSeparator(), "\n");
    } catch (UnsupportedLineEndingException e) {
      throw new IllegalArgumentException(e);
    }
  }
}
