package org.drjekyll.adocfmt.internal;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;
import org.drjekyll.adocfmt.internal.text.AsciiWhitespace;

/**
 * Collects the lines of one list, from its first item to the line that ends it for Asciidoctor, and
 * writes them to the output with the target bullet unless that would change their nesting.
 *
 * <p>Asciidoctor nests an item one level deeper wherever a list switches to another marker, also
 * across blank lines and attached blocks, so the decision must cover the whole list. Taking in too
 * many lines only means fewer conversions; ending a list too early could change its nesting.
 */
class BulletList {

  // Asciidoctor renders a line such as '- - -' or '* * *' as a thematic break where a block starts.
  private static final Pattern THEMATIC_BREAK = Pattern.compile("([-*])( +)\\1\\2\\1");

  // Items of unordered, ordered, callout and description lists, indented or not.
  private static final Pattern LIST_ITEM =
      Pattern.compile(
          "[ \\t]*(?:-|\\*+|\\.+|\\d+\\.|[A-Za-z]\\.|[IVXivx]+\\)|<(?:\\d+|\\.)>)[ \\t]+\\S.*"
              + "|[ \\t]*[^/ \\t].*?(?::{2,4}|;;)(?:[ \\t].*)?",
          Pattern.DOTALL);

  // Block attribute lines and block titles keep a list continuation attached to the next block.
  private static final Pattern BLOCK_METADATA = Pattern.compile("\\[.*|\\.[^. ].*", Pattern.DOTALL);

  private static final String LIST_CONTINUATION = "+";

  private final List<String> lines = new ArrayList<>();

  private final BitSet bulletItems = new BitSet();

  private final String target;

  private final String replaced;

  private final Pattern targetItem;

  private final Collection<String> output;

  private boolean keepsBullets;

  private boolean afterBlankLine;

  private boolean attached;

  /**
   * Creates an empty list that writes its lines to the output.
   *
   * @param target the bullet that the list's bullet items get
   * @param replaced the bullet that the target bullet replaces
   * @param output where the lines go, in their order
   */
  BulletList(String target, String replaced, Collection<String> output) {
    this.target = target;
    this.replaced = replaced;
    this.output = output;
    targetItem = Pattern.compile("[ \\t]*" + Pattern.quote(target) + ".*", Pattern.DOTALL);
  }

  /**
   * Adds a line outside a delimited block, ending the list before it where Asciidoctor does.
   *
   * @param line the line
   * @param bulletItem whether the line is a list item with a bullet that may be replaced
   * @param blockStart whether a block can start at the line, so that it can start a list
   */
  void add(String line, boolean bulletItem, boolean blockStart) {
    if (endsBefore(line)) {
      flush();
    }
    if (!bulletItem && lines.isEmpty() && !(blockStart && LIST_ITEM.matcher(line).matches())) {
      output.add(line);
      return;
    }
    if (bulletItem) {
      bulletItems.set(lines.size());
    }
    lines.add(line);
    String stripped = AsciiWhitespace.stripTrailing(line);
    keepsBullets |=
        targetItem.matcher(stripped).matches() || THEMATIC_BREAK.matcher(stripped).matches();
    if (AsciiWhitespace.isBlank(line)) {
      afterBlankLine = true;
    } else {
      afterBlankLine = false;
      attached =
          LIST_CONTINUATION.equals(stripped)
              || (attached && BLOCK_METADATA.matcher(stripped).matches());
    }
  }

  /** Adds the opening delimiter of a block, which ends the list unless attached with '+'. */
  void addBlockDelimiter(String line) {
    if (!attached) {
      flush();
    }
    addVerbatim(line);
  }

  /** Adds a line of a delimited block, which never carries a bullet of the list. */
  void addVerbatim(String line) {
    if (lines.isEmpty()) {
      output.add(line);
    } else {
      lines.add(line);
      afterBlankLine = false;
      attached = false;
    }
  }

  /** Writes the collected lines to the output and starts over. */
  void flush() {
    for (int i = 0; i < lines.size(); i++) {
      String line = lines.get(i);
      output.add(
          !keepsBullets && bulletItems.get(i) && line.startsWith(replaced)
              ? target + line.substring(replaced.length())
              : line);
    }
    lines.clear();
    bulletItems.clear();
    keepsBullets = false;
    afterBlankLine = false;
    attached = false;
  }

  // A line other than a list item or a list continuation ends the list after a blank line.
  private boolean endsBefore(String line) {
    return afterBlankLine
        && !attached
        && !AsciiWhitespace.isBlank(line)
        && !LIST_ITEM.matcher(line).matches()
        && !LIST_CONTINUATION.equals(AsciiWhitespace.stripTrailing(line));
  }
}
