package org.drjekyll.adocfmt.internal;

import java.util.ArrayList;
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
    boolean listHasAsterisk = false;
    BulletContext context = BulletContext.BLOCK_START;

    for (String line : lines) {
      if (bt.isOpen()) {
        flushListBuffer(result, listBuffer, listHasAsterisk);
        listBuffer.clear();
        listHasAsterisk = false;
        result.add(line);
        if (bt.tryClose(line) != null) {
          context = BulletContext.BLOCK_START;
        }
        continue;
      }
      if (BlockDelimiter.isBlockDelimiter(line)) {
        flushListBuffer(result, listBuffer, listHasAsterisk);
        listBuffer.clear();
        listHasAsterisk = false;
        result.add(line);
        bt.open(line);
        continue;
      }
      if ((line.startsWith("- ") || line.startsWith("* ")) && context != BulletContext.PARAGRAPH) {
        if (line.startsWith("* ")) {
          listHasAsterisk = true;
        }
        listBuffer.add(line);
        context = BulletContext.LIST;
      } else {
        flushListBuffer(result, listBuffer, listHasAsterisk);
        listBuffer.clear();
        listHasAsterisk = false;
        result.add(line);
        context = next(context, line);
      }
    }
    flushListBuffer(result, listBuffer, listHasAsterisk);

    lines.clear();
    lines.addAll(result);
  }

  private static BulletContext next(BulletContext context, String line) {
    if (line.isBlank() || line.matches("=+ .*")) {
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

  private static void flushListBuffer(
      List<String> result, List<String> buffer, boolean hasAsterisk) {
    for (String line : buffer) {
      result.add(!hasAsterisk && line.startsWith("- ") ? "* " + line.substring(2) : line);
    }
  }
}
