package org.drjekyll.adocfmt.internal.line;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.drjekyll.adocfmt.AsciidocFormatterConfig;

/**
 * Replaces explicit ordered-list numbers (e.g. {@code 1. }, {@code 2. }) with the AsciiDoc
 * auto-numbering marker {@code . }.
 */
public class OrderedListMarkerNormalizer implements LineTransformer {

  private static final Pattern EXPLICIT_MARKER = Pattern.compile("[0-9]+\\.[ \t]");

  /** {@inheritDoc} */
  @Override
  public boolean applies(AsciidocFormatterConfig config) {
    return config.isNormalizeOrderedListMarkers();
  }

  /** {@inheritDoc} */
  @Override
  public String transform(String line) {
    Matcher marker = EXPLICIT_MARKER.matcher(line);
    return marker.lookingAt() ? ". " + line.substring(marker.end()) : line;
  }
}
