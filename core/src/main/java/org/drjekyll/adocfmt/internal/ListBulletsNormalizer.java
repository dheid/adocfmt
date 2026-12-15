package org.drjekyll.adocfmt.internal;

import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.ListBullet;
import org.drjekyll.adocfmt.internal.block.BlockDelimiter;
import org.drjekyll.adocfmt.internal.block.BlockTracker;

@RequiredArgsConstructor
public class ListBulletsNormalizer implements Runnable {

  private static final String ASTERISK = "* ";
  private static final String HYPHEN = "- ";

  private final List<String> lines;

  private final ListBullet bullet;

  @Override
  public void run() {
    BlockTracker bt = new BlockTracker();
    List<String> result = new ArrayList<>(lines.size());
    BulletList list =
        switch (bullet) {
          case ASTERISK -> new BulletList(ASTERISK, HYPHEN, result);
          case HYPHEN -> new BulletList(HYPHEN, ASTERISK, result);
        };
    ListContextTracker context = new ListContextTracker();

    for (String line : lines) {
      if (bt.isOpen()) {
        list.addVerbatim(line);
        if (bt.tryClose(line) != null) {
          context.startBlock();
        }
      } else if (BlockDelimiter.isBlockDelimiter(line)) {
        list.addBlockDelimiter(line);
        bt.open(line);
      } else {
        addLine(line, list, context);
      }
    }
    list.flush();

    lines.clear();
    lines.addAll(result);
  }

  private static void addLine(String line, BulletList list, ListContextTracker context) {
    boolean blockStart = !context.isParagraph();
    boolean bulletItem = blockStart && (line.startsWith(HYPHEN) || line.startsWith(ASTERISK));
    list.add(line, bulletItem, blockStart);
    if (bulletItem) {
      context.startListItem();
    } else {
      context.follow(line);
    }
  }
}
