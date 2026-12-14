package org.drjekyll.adocfmt;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * Measures the time each transformation needs for a large generated document and checks it against
 * the budget of docs/PERFORMANCE.md. It depends on the machine, so it only runs on request.
 */
@EnabledIfSystemProperty(named = "performance", matches = "true")
class FormatterPerformanceTest {

  private static final int DOCUMENT_SIZE = 1024 * 1024;
  private static final int WARM_UP_RUNS = 5;
  private static final int MEASURED_RUNS = 5;
  private static final Duration BUDGET_PER_MEBIBYTE = Duration.ofMillis(150);

  private static final String SECTION =
      """
      == a section about the formatter ==

      The first sentence explains the idea. The second one adds detail, e.g. an example! Is it clear?
      A third sentence follows on its own line.

      - first item with trailing blanks
      - second item. It has two sentences.

      1. one
      2. two


      [source,java]
      --------
      record Point(int x, int y) {}
      --------

      |===
      |Name |Description |Default

      |alpha |The first option |true
      |beta |The second option, which has a longer description |false
      |===

      """;

  @Test
  // The printed table is the report of this test, which only runs on request.
  @SuppressWarnings("PMD.SystemPrintln")
  void eachTransformationStaysWithinItsBudget() {
    String document =
        IntStream.range(0, DOCUMENT_SIZE / SECTION.length() + 1)
            .mapToObj(index -> SECTION)
            .collect(Collectors.joining());

    Map<String, Duration> durations = new LinkedHashMap<>();
    configurations()
        .forEach((name, config) -> durations.put(name, fastestRun(config.build(), document)));
    durations.forEach(
        (name, duration) -> System.out.printf("%-32s %5d ms%n", name, duration.toMillis()));

    assertThat(durations)
        .allSatisfy(
            (name, duration) -> assertThat(duration).as(name).isLessThan(BUDGET_PER_MEBIBYTE));
  }

  private static Map<String, AsciidocFormatterConfig.AsciidocFormatterConfigBuilder>
      configurations() {
    Map<String, AsciidocFormatterConfig.AsciidocFormatterConfigBuilder> configurations =
        new LinkedHashMap<>();
    configurations.put("no transformation", none());
    configurations.put("normalizeSetextHeadings", none().normalizeSetextHeadings(true));
    configurations.put("ensureSourceDelimiters", none().ensureSourceDelimiters(true));
    configurations.put("normalizeBlockDelimiters", none().normalizeBlockDelimiters(true));
    configurations.put("formatTables", none().formatTables(true));
    configurations.put("removeTrailingWhitespace", none().removeTrailingWhitespace(true));
    configurations.put(
        "removeTrailingHeaderEqualsSign", none().removeTrailingHeaderEqualsSign(true));
    configurations.put("titleCase", none().titleCase(true));
    configurations.put("normalizeOrderedListMarkers", none().normalizeOrderedListMarkers(true));
    configurations.put("ensureHeadingBlankLines", none().ensureHeadingBlankLines(true));
    configurations.put("normalizeListBullets", none().normalizeListBullets(true));
    configurations.put("oneSentencePerLine", none().oneSentencePerLine(true));
    configurations.put("collapseConsecutiveBlankLines", none().collapseConsecutiveBlankLines(true));
    return configurations;
  }

  private static AsciidocFormatterConfig.AsciidocFormatterConfigBuilder none() {
    return AsciidocFormatterConfig.builder().formatTables(false);
  }

  private static Duration fastestRun(AsciidocFormatterConfig config, String document) {
    AsciidocFormatter formatter = new AsciidocFormatter(config);
    return IntStream.range(0, WARM_UP_RUNS + MEASURED_RUNS)
        .mapToObj(run -> timed(formatter, document))
        .skip(WARM_UP_RUNS)
        .min(Duration::compareTo)
        .orElseThrow();
  }

  private static Duration timed(AsciidocFormatter formatter, String document) {
    long start = System.nanoTime();
    try {
      formatter.format(document);
    } catch (UnsupportedLineEndingException exception) {
      throw new IllegalStateException("The generated document has one line ending", exception);
    }
    return Duration.ofNanos(System.nanoTime() - start);
  }
}
