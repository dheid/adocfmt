# Performance

adocfmt runs in pre-commit hooks and CI on every `.adoc` file, so start-up time and throughput matter. Read this before
changing a transformer's algorithm or a regular expression, and before optimizing anything.

## Budgets

Measured on 2026-12-14 with an AMD Ryzen 7 5800X (16 threads) and Java 25, jar from `./mvnw package`:

|                             What                              |      Measured       | Budget |
|---------------------------------------------------------------|---------------------|--------|
| Start of the CLI for one small file (`java -jar adocfmt.jar`) | 0.14 s, 70 MB       | 0.5 s  |
| `--check` over 576 small files (550 KB, copies of fixtures)   | 0.42 s, 135 MB      | 1.5 s  |
| One transformation on a 1 MiB document, warmed up             | 4–18 ms (see below) | 150 ms |

The slowest transformations are `formatTables` and `oneSentencePerLine` (18 ms each), then
`ensureHeadingBlankLines` (12 ms); doing nothing but splitting and joining the lines takes 7 ms.

The budgets leave room for slower CI machines. A change that exceeds one needs a reason in the pull request.

## Measuring

The timed test `FormatterPerformanceTest` formats a generated 1 MiB document once per transformation and fails when one
exceeds its budget. It is skipped unless requested:

```bash
./mvnw -B test -pl core -am -Dtest=FormatterPerformanceTest -Dperformance=true
```

For the CLI, build the jar (`./mvnw -B package`) and time it, for example
`/usr/bin/time -f '%es %MkB' java -jar cli/target/adocfmt.jar --check <directory>`.

## Rules

- Measure before optimizing: the timed test, or a profile with JDK Flight Recorder
  (`java -XX:StartFlightRecording=filename=adocfmt.jfr -jar cli/target/adocfmt.jar --check <directory>`).
- Give the numbers before and after in the pull request.
- No algorithm that is super-linear in the length of the document, and no regular expression with catastrophic
  backtracking.
- No readability traded for a micro-optimization without a measurement that justifies it.

