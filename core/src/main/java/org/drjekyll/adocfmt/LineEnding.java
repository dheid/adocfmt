package org.drjekyll.adocfmt;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Represents the line ending styles recognised by the formatter.
 *
 * <p>Use {@link #determineLineEnding(CharSequence)} to detect the style used in a document.
 */
@RequiredArgsConstructor
@Getter
public enum LineEnding {

  /** Unix line ending ({@code \n}). */
  LF("\n", Pattern.compile("\n")),

  /** Windows line ending ({@code \r\n}). */
  CRLF("\r\n", Pattern.compile("\r\n")),

  /** Legacy Mac line ending ({@code \r}). */
  CR("\r", Pattern.compile("\r"));

  /**
   * The characters that end a line in this style.
   *
   * @return the line ending characters, for example {@code "\r\n"}
   */
  private final String lineEnding;

  /**
   * A pattern that matches one line ending of this style, for splitting text into lines.
   *
   * @return the compiled pattern
   */
  private final Pattern splitPattern;

  /**
   * Analyses {@code charSequence} and returns the single line ending style it uses.
   *
   * @param charSequence the text to analyse; must not be {@code null}
   * @return an {@link Optional} containing the detected {@link LineEnding}, or {@link
   *     Optional#empty()} if the text contains no line endings
   * @throws UnsupportedLineEndingException if the text mixes more than one line ending style
   */
  public static Optional<LineEnding> determineLineEnding(CharSequence charSequence)
      throws UnsupportedLineEndingException {
    Set<LineEnding> found = EnumSet.noneOf(LineEnding.class);
    for (int i = 0; i < charSequence.length(); i++) {
      addStyleAt(charSequence, i, found);
    }
    if (found.size() > 1) {
      throw new UnsupportedLineEndingException("Mixed line endings in file");
    }
    return found.stream().findFirst();
  }

  /** Adds the style of the line ending that starts at {@code index}, if one does. */
  private static void addStyleAt(CharSequence text, int index, Collection<LineEnding> found) {
    char ch = text.charAt(index);
    if (ch == '\r') {
      boolean followedByLineFeed = index + 1 < text.length() && text.charAt(index + 1) == '\n';
      found.add(followedByLineFeed ? CRLF : CR);
    } else if (ch == '\n' && (index == 0 || text.charAt(index - 1) != '\r')) {
      found.add(LF);
    }
  }
}
