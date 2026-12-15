package org.drjekyll.adocfmt.internal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.internal.block.BlockDelimiter;
import org.drjekyll.adocfmt.internal.block.BlockTracker;

@RequiredArgsConstructor
public class ListBulletsNormalizer implements Runnable {

  private final List<String> lines;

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
      if ((line.startsWith("- ") || line.startsWith("* ")) && !context.isParagraph()) {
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

  // A list that uses '*' somewhere keeps its bullets; otherwise all of them become '*'.
  private static void flushListBuffer(Collection<String> result, Collection<String> buffer) {
    boolean hasAsterisk = buffer.stream().anyMatch(line -> line.startsWith("* "));
    for (String line : buffer) {
      result.add(!hasAsterisk && line.startsWith("- ") ? "* " + line.substring(2) : line);
    }
    buffer.clear();
  }
}
