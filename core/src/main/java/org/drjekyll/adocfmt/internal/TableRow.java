package org.drjekyll.adocfmt.internal;

import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

/** The cells of one table row, which may come from several source lines. */
@Getter(AccessLevel.PACKAGE)
final class TableRow implements TableElement {
  private final List<TableCell> cells = new ArrayList<>();

  @Setter(AccessLevel.PACKAGE)
  private boolean multiline;
}
