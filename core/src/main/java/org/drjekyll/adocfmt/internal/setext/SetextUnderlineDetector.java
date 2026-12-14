package org.drjekyll.adocfmt.internal.setext;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

/**
 * Detects setext-style heading underline lines and returns the corresponding heading level.
 *
 * <p>Setext underlines use a single repeated character: {@code =} for level 0, {@code -} for level
 * 1, {@code ~} for level 2, {@code ^} for level 3, and {@code +} for level 4. The underline must be
 * at least as long as the title line.
 */
@UtilityClass
public class SetextUnderlineDetector {

  private final String NO_TITLE_STARTS = "=[.:*-|+";

  // The position of a character is the heading level it underlines.
  private final String UNDERLINE_CHARS = "=-~^+";

  /**
   * Tests whether {@code underlineLine} is a setext underline for {@code titleCandidate}.
   *
   * @param titleCandidate the line that may be a heading title; must not be {@code null}
   * @param underlineLine the immediately following line to test; must not be {@code null}
   * @return the zero-based heading level (0 = {@code =}, 1 = {@code -}, 2 = {@code ~}, 3 = {@code
   *     ^}, 4 = {@code +}) if the pair forms a setext heading, or {@code null} if it does not
   */
  @Nullable
  public Integer detectSetextUnderline(CharSequence titleCandidate, CharSequence underlineLine) {
    if (titleCandidate.isEmpty()
        || underlineLine.length() < titleCandidate.length()
        || NO_TITLE_STARTS.indexOf(titleCandidate.charAt(0)) >= 0
        || startsWithDoubleSlash(titleCandidate)) {
      return null;
    }
    char underlineChar = underlineLine.charAt(0);
    int level = UNDERLINE_CHARS.indexOf(underlineChar);
    return level >= 0 && underlineLine.chars().allMatch(c -> c == underlineChar) ? level : null;
  }

  private boolean startsWithDoubleSlash(CharSequence text) {
    return text.length() > 1 && text.charAt(0) == '/' && text.charAt(1) == '/';
  }
}
