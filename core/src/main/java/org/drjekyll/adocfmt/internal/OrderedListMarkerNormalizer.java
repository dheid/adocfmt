package org.drjekyll.adocfmt.internal;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.internal.block.BlockDelimiter;
import org.drjekyll.adocfmt.internal.block.BlockTracker;
import org.drjekyll.adocfmt.internal.text.AsciiWhitespace;

/**
 * Replaces explicit ordered-list numbers (e.g. {@code 1. }, {@code 2. }) with the AsciiDoc
 * auto-numbering marker {@code . }. A numbered line that continues a paragraph is kept.
 */
@RequiredArgsConstructor
public class OrderedListMarkerNormalizer implements Runnable {

  private static final Pattern EXPLICIT_MARKER = Pattern.compile("[0-9]+\\.[ \t]");

  // DOTALL in all patterns: U+2028, U+2029 and U+0085 are ordinary characters for Asciidoctor,
  // not line ends.

  // Bullets, numbers, callouts and description list terms
  private static final Pattern LIST_ITEM =
      Pattern.compile(
          "[ \t]*(?:\\*{1,5}|\\.{1,5}|-|[0-9]+\\.|<(?:[0-9]+|\\.)>)[ \t]+[^ \t].*"
              + "|(?!//|[=:\\[.]).*?(?::{2,4}|;;)(?:[ \t].*)?",
          Pattern.DOTALL);

  private static final Pattern DIRECTIVE =
      Pattern.compile("(?:ifdef|ifndef|ifeval|endif)::.*", Pattern.DOTALL);

  // Block macros and breaks are complete blocks of one line.
  private static final Pattern ONE_LINE_BLOCK =
      Pattern.compile("(?:image|video|audio|toc|include)::[^ ]*\\[.*]|'''|<<<", Pattern.DOTALL);

  private static final String OPEN_BLOCK_DELIMITER = "--";

  private static final String LIST_CONTINUATION = "+";

  private final List<String> lines;

  @Override
  public void run() {
    BlockTracker blocks = new BlockTracker();
    ListContextTracker context = new ListContextTracker();
    for (int i = 0; i < lines.size(); i++) {
      String line = lines.get(i);
      if (blocks.isOpen()) {
        if (blocks.tryClose(line) != null) {
          context.startBlock();
        }
      } else if (BlockDelimiter.isBlockDelimiter(line)) {
        blocks.open(line);
      } else {
        lines.set(i, normalize(line, context));
      }
    }
  }

  private static String normalize(String line, ListContextTracker context) {
    String content = AsciiWhitespace.stripTrailing(line);
    if (OPEN_BLOCK_DELIMITER.equals(content)) {
      context.startBlock();
    } else if (LIST_CONTINUATION.equals(content) && !context.isParagraph()) {
      continueList(line, context);
    } else if (!isTransparent(line, context)) {
      return normalizeText(line, context);
    }
    return line;
  }

  private static String normalizeText(String line, ListContextTracker context) {
    if (context.isParagraph() || !LIST_ITEM.matcher(line).matches()) {
      context.follow(line);
      return line;
    }
    Matcher marker = EXPLICIT_MARKER.matcher(line);
    if (marker.lookingAt()) {
      context.startNumberedItem();
      return ". " + line.substring(marker.end());
    }
    context.startListItem();
    return line;
  }

  // A paragraph attached with "+" is only ended by an item of a list that is open, so a number
  // after it is text unless the list is numbered.
  private static void continueList(String line, ListContextTracker context) {
    if (context.isNumberedList()) {
      return;
    }
    if (context.isBlockStart()) {
      context.follow(line);
    } else {
      context.startBlock();
    }
  }

  private static boolean isTransparent(String line, ListContextTracker context) {
    return DIRECTIVE.matcher(line).matches()
        || (context.isBlockStart() && ONE_LINE_BLOCK.matcher(line).matches());
  }
}
