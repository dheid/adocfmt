package org.drjekyll.adocfmt.internal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.internal.block.BlockDelimiter;
import org.drjekyll.adocfmt.internal.block.BlockTracker;
import org.drjekyll.adocfmt.internal.text.AsciiWhitespace;

@RequiredArgsConstructor
public class ListBulletsNormalizer implements Runnable {

  private final List<String> lines;

  @Override
  public void run() {
    BlockTracker bt = new BlockTracker();
    List<String> result = new ArrayList<>(lines.size());
    List<String> listBuffer = new ArrayList<>();
    BulletContext context = BulletContext.BLOCK_START;

    for (String line : lines) {
      if (bt.isOpen()) {
        flushListBuffer(result, listBuffer);
        result.add(line);
        if (bt.tryClose(line) != null) {
          context = BulletContext.BLOCK_START;
        }
        continue;
      }
      if (BlockDelimiter.isBlockDelimiter(line)) {
        flushListBuffer(result, listBuffer);
        result.add(line);
        bt.open(line);
        continue;
      }
      if ((line.startsWith("- ") || line.startsWith("* ")) && context != BulletContext.PARAGRAPH) {
        listBuffer.add(line);
        context = BulletContext.LIST;
      } else {
        flushListBuffer(result, listBuffer);
        result.add(line);
        context = next(context, line);
      }
    }
    flushListBuffer(result, listBuffer);

    lines.clear();
    lines.addAll(result);
  }

  private static BulletContext next(BulletContext context, String line) {
    if (AsciiWhitespace.isBlank(line) || line.matches("=+ .*")) {
      return BulletContext.BLOCK_START;
    }
    if (context == BulletContext.BLOCK_START && isBlockMetadata(line)) {
      return BulletContext.BLOCK_START;
    }
    return context == BulletContext.LIST ? BulletContext.LIST : BulletContext.PARAGRAPH;
  }

  private static boolean isBlockMetadata(String line) {
    return line.startsWith("[")
        || line.startsWith(":")
        || line.startsWith("//")
        || line.matches("\\.[^. ].*");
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
