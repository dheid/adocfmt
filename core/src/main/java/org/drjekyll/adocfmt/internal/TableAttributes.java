package org.drjekyll.adocfmt.internal;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.drjekyll.adocfmt.internal.text.AsciiWhitespace;

/** What the attribute line in front of a table says about it. */
record TableAttributes(boolean explicitHeader, boolean hasColumns, int columnCountHint) {

  private static final TableAttributes NONE =
      new TableAttributes(/* explicitHeader= */ false, /* hasColumns= */ false, 0);

  // DOTALL: U+2028, U+2029 and U+0085 are ordinary characters for Asciidoctor, not line ends.
  private static final Pattern TITLE_PATTERN = Pattern.compile("^\\..*\\s*$", Pattern.DOTALL);
  private static final Pattern ATTRIBUTE_LINE_PATTERN =
      Pattern.compile("^\\[.*\\]\\s*$", Pattern.DOTALL);
  private static final Pattern COLS_ATTRIBUTE_PATTERN =
      Pattern.compile("cols\\s*=\\s*\"([^\"]*)\"");

  /** Reads the attribute line of the table that starts at {@code start}. */
  static TableAttributes readFrom(List<String> lines, int start) {
    int previous = start - 1;
    if (previous >= 0 && TITLE_PATTERN.matcher(lines.get(previous)).matches()) {
      previous--;
    }
    if (previous < 0 || !ATTRIBUTE_LINE_PATTERN.matcher(lines.get(previous)).matches()) {
      return NONE;
    }
    String attributes = lines.get(previous);
    boolean hasColumns = attributes.contains("cols=");
    return new TableAttributes(
        attributes.contains("header"), hasColumns, hasColumns ? countColumns(attributes) : 0);
  }

  private static int countColumns(String attributes) {
    Matcher matcher = COLS_ATTRIBUTE_PATTERN.matcher(attributes);
    if (!matcher.find() || AsciiWhitespace.isBlank(matcher.group(1))) {
      return 0;
    }
    return matcher.group(1).split(",").length;
  }
}
