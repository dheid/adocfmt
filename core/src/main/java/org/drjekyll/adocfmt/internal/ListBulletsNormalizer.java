package org.drjekyll.adocfmt.internal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.ListBullet;
import org.drjekyll.adocfmt.internal.block.BlockDelimiter;
import org.drjekyll.adocfmt.internal.block.BlockTracker;
import org.drjekyll.adocfmt.internal.text.AsciiWhitespace;

@RequiredArgsConstructor
public class ListBulletsNormalizer implements Runnable {

  private static final String ASTERISK = "* ";
  private static final String HYPHEN = "- ";

  // Asciidoctor renders a line such as '- - -' or '* * *' as a thematic break where a block starts.
  private static final Pattern THEMATIC_BREAK = Pattern.compile("([-*])( +)\\1\\2\\1");

  private final List<String> lines;

  private final ListBullet bullet;

  @Override
  public void run() {
    BlockTracker bt = new BlockTracker();
    List<String> result = new ArrayList<>(lines.size());
    List<String> listBuffer = new ArrayList<>();
    ListContextTracker context = new ListContextTracker();

    for (String line : lines) {
      if (bt.isOpen()) {
        flushListBuffer(result, listBuffer);
        result.add(line);
        if (bt.tryClose(line) != null) {
          context.startBlock();
        }
        continue;
      }
      if (BlockDelimiter.isBlockDelimiter(line)) {
        flushListBuffer(result, listBuffer);
        result.add(line);
        bt.open(line);
        continue;
      }
      if ((line.startsWith(HYPHEN) || line.startsWith(ASTERISK)) && !context.isParagraph()) {
        listBuffer.add(line);
        context.startListItem();
      } else {
        flushListBuffer(result, listBuffer);
        result.add(line);
        context.follow(line);
      }
    }
    flushListBuffer(result, listBuffer);

    lines.clear();
    lines.addAll(result);
  }

  // A list that uses the target bullet somewhere keeps its bullets, since the other one marks a
  // nested level there; so does one with a thematic break that would change with its bullet.
  private void flushListBuffer(Collection<String> result, Collection<String> buffer) {
    String target =
        switch (bullet) {
          case ASTERISK -> ASTERISK;
          case HYPHEN -> HYPHEN;
        };
    String replaced = ASTERISK.equals(target) ? HYPHEN : ASTERISK;
    boolean keep =
        buffer.stream()
            .anyMatch(line ->
                line.startsWith(target)
                    || THEMATIC_BREAK.matcher(AsciiWhitespace.stripTrailing(line)).matches());
    for (String line : buffer) {
      result.add(!keep && line.startsWith(replaced) ? target + line.substring(2) : line);
    }
    buffer.clear();
  }
}
