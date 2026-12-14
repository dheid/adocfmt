# Code quality rules

The yardstick for every line of Java in `core` and `cli`, production and test code alike, and for every review of it.
[AGENTS.md](../AGENTS.md) (section 5, "Code quality") points here and lists the rules that are broken most easily.

The rules apply to new and changed code. Existing code that breaks them is improved when it is touched (section 7);
known deviations that need more than that are listed in section 10. Formatting is not covered here: Spotless applies
Google Java Format on every build.

## 1. Naming

- Names say what a thing is, in full English words: `headingLevel`, not `hl` or `lvl`. No encodings or prefixes (`m_`,
  `I…`, `…Impl`) and no noise words that say nothing about the role (`Manager`, `Helper`, `Util`, `Data`, `Info`,
  `Processor`): `TitleCaseTransformer`, not `TitleHelper`.
- One word per concept across the code base: a class that rewrites lines is a `…Transformer`, `…Normalizer`,
  `…Remover` or `…Collapser` like its neighbours; do not introduce a synonym for an existing concept.
- Classes and records are nouns, methods are verbs (`format`, `collapse`, `detectLineEnding`), booleans read as
  predicates (`isProtected`, `hasTrailingWhitespace`, `endsWithNewline`).
- No magic numbers or strings in new code: name every value with a meaning as a `private static final` constant in
  `UPPER_SNAKE_CASE` next to its consumer (`MAX_SETEXT_LEVEL`, `LISTING_DELIMITER`). `0`, `1` and `""` in their plain
  arithmetic or empty-value sense need no name.

## 2. Modern Java, used deliberately

The code base targets Java 17 (`maven.compiler.release`), so these features are available everywhere:

- `record` for immutable values (a parsed line, a table cell, a detection result).
- `enum` for closed sets of values, with behaviour where it belongs to the value (`LineEnding`, `TableLayout`), never
  `int` or `String` constants.
- `switch` expressions over enums and sealed types instead of `if`/`else if` chains; let the compiler check that every
  case is covered instead of adding a `default` branch that hides a new constant. Pattern matching for `instanceof`
  instead of a cast after the check.
- `sealed` interfaces where the set of implementations is closed.
- **No `var`** (local variables, loops, lambda parameters, `try`-with-resources), tests included: write the type, so it
  is readable without an IDE, for example in a diff (maintainer decision on
  [#116](https://github.com/dheid/adocfmt/issues/116)).
- `Optional` only as a return type, never as a field or parameter. Never return `null` for an empty result: return an
  empty collection, an empty `Optional` or an empty string. A `@Nullable` (JSpecify) return value needs a reason.
- Streams and lambdas where they read better than a loop; a plain loop where they would not (index arithmetic,
  look-ahead and look-behind over lines, early exit).

## 3. Lombok

- Use Lombok for accessors, constructors and `equals`/`hashCode` that would otherwise be written by hand (`@Getter`,
  `@RequiredArgsConstructor`, `@EqualsAndHashCode`, `@Builder`), with the narrowest access level that works
  (`@Getter(AccessLevel.PACKAGE)`). Write a method by hand only when it does more than that.
- Avoid `@Data`, `@Value` and `@SneakyThrows`: the first two generate more than is asked for (setters, public
  accessors for every field), the last hides checked exceptions from the caller. Prefer a `record` to `@Value` for a
  new value type.
- Lombok is compile-time only and never a runtime dependency of `core` ([AGENTS.md](../AGENTS.md) section 2).

## 4. Design

- **Immutability by default:** `final` fields, no setters, defensive copies or unmodifiable views of collections that
  cross a class boundary. `AsciidocFormatterConfig` is built once and never changed.
- **Encapsulation:** instance fields are `private`; expose behaviour, not state. Classes are `final` unless they are
  designed for extension, and only the root package `org.drjekyll.adocfmt` is public API; everything under `internal`
  may change in any release.
- **No new mutable `static` state.** Constants only; collaborators (a clock, a file system access, a locale) are
  passed in through constructors, so tests can replace them.
- **Fail fast at the public API:** check arguments where they enter the public API with JDK means, because `core`
  takes no new runtime dependency (maintainer decision on [#116](https://github.com/dheid/adocfmt/issues/116)):
  `Objects.requireNonNull(value, "value")` for `null`, and an `IllegalArgumentException` or `IllegalStateException`
  whose message names the offending value for anything else. Internal code relies on these checks and on its own
  invariants instead of repeating them.
- **Exceptions:** use them for errors, never for control flow and never to return a regular result. Never swallow one:
  handle it, or rethrow it with context (`new UncheckedIOException("Cannot read " + file, e)`), keeping the cause.
  Throw narrow, well-named types (`UnsupportedLineEndingException`) rather than `RuntimeException`. The CLI reports
  errors as [docs/cli-guidelines.md](cli-guidelines.md) prescribes.
- **Resources:** always `try`-with-resources for streams, readers and writers.
- **Comments say why, not what.** Before writing one, try a better name or an extracted method. No commented-out code,
  no comments that repeat the code. Public types and non-trivial public methods of the API get Javadoc.

## 5. Honest test APIs

Tests use the API a production caller would use. **No `@VisibleForTesting`** (or a home-made equivalent), no widened
visibility for tests only, and no reflection or `setAccessible` in tests. Behaviour that cannot be tested through the
existing API is a design signal: split the class, extract the logic into a small class with its own honest API, and
test that class. Package-private classes under `internal` are fine to test directly from the same package, because
that is their API.

## 6. Clean Code yardstick

The yardstick for your own review ([AGENTS.md](../AGENTS.md) section 4, step 8), in addition to sections 1–5:

- **Stepdown rule:** a class reads top-down; public methods and high-level steps first, the details they call below.
  Declare variables close to their use, keep scopes small, avoid deep nesting with guard clauses and early returns.
- **Small functions** that do one thing at one level of abstraction; if a block can be named, extract it.
- **At most three parameters;** group related ones in a `record`. No flag (boolean) arguments that switch behaviour:
  write two methods. No output parameters.
- **Command–Query Separation:** a method either changes state or returns information, not both; no hidden side
  effects.
- **Cohesive, small classes** with one reason to change (most methods use most fields). A transformation is its own
  class composed in `AsciidocFormatter` ([AGENTS.md](../AGENTS.md) section 5, "Architectural patterns").
- **Law of Demeter:** talk to direct collaborators, do not reach through them (`a.getB().getC().doIt()`); put
  behaviour next to the data it uses.
- **SOLID:** single responsibility, open for extension by adding a class rather than editing a switch, substitutable
  implementations, small interfaces, dependencies on abstractions the module owns. Prefer composition over inheritance.
- **DRY, without the wrong abstraction:** each piece of knowledge (a delimiter, a protected-region rule) lives in one
  place; code that only looks alike stays apart, because a wrong abstraction costs more than duplication.
- **KISS and YAGNI:** the simplest design that passes the tests; no speculative options, hooks or parameters "for
  later".

## 7. Boy Scout Rule

Leave the code a little cleaner than you found it, within the scope limits of [AGENTS.md](../AGENTS.md) section 2
(maintainer decision on [#116](https://github.com/dheid/adocfmt/issues/116)):

- **Where:** only in files the task already changes. Problems elsewhere become an issue, labelled as
  [AGENTS.md](../AGENTS.md) section 7 requires.
- **What:** small, safe, behaviour-preserving cleanups: a misleading name, dead code, a stale comment, a missing test,
  outdated documentation, a suppression that can be fixed (section 8), a violation of these rules. Never a change to
  formatting output, the public API, CLI flags or exit statuses: those are breaking ([AGENTS.md](../AGENTS.md)
  section 2) and need their own spec.
- **How:** in its own commit in the same pull request (`refactor:`, `docs:`, `test:`, `ci:`), never mixed into the
  commit of the behaviour change, with the tests green before and after. A cleanup must not lower coverage or weaken a
  check.
- **Too big** for a few minutes, or more than a handful of lines outside the task's own change? Open an issue instead.

## 8. Suppressions are the last resort

**A finding is fixed, not silenced,** because a suppression also hides every later defect at the same place. This
covers every way around a check: `@SuppressWarnings`, `// NOPMD`, `// spotless:off`, baseline or filter file entries,
excluded rules or paths, lowered thresholds (coverage included), compiler flags, skipped plugins and dismissed
code-scanning or Scorecard alerts.

- Fix the cause first: restructure the code, split the class, use another API.
- Suppress only a **provable false positive** or a finding caused by code outside this project (a library, generated
  code), and only when no reasonable change to our code avoids it. Effort, time pressure, a red build or legacy code
  are never reasons.
- Keep it as narrow as possible: one rule, on the smallest declaration or line, never a whole class, package or
  wildcard. Put the reason next to it, saying why the finding cannot be fixed, and list every new suppression in the
  pull request description.
- Existing suppressions are no precedent: never copy one, and remove those in code you touch if the finding can be
  fixed (section 7).

This replaces the *Baseline* convention of [#83](https://github.com/dheid/adocfmt/issues/83) for every check it
introduces.

## 9. Rules that tools enforce

Rules a tool can check are enforced by the build once the issue that introduces the tool is done, so that reviews do
not have to catch them. Until then, the review catches them. Rules not listed stay with the review.

|                                                                                                                  Rule                                                                                                                   |                                                                                                                                        Tool                                                                                                                                        |                                                 Issue                                                  |
|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------|
| Formatting                                                                                                                                                                                                                              | Spotless (Google Java Format)                                                                                                                                                                                                                                                      | in place                                                                                               |
| No compiler warnings (raw types, unchecked, deprecation); Javadoc on the public API                                                                                                                                                     | `javac -Xlint:all -Werror`, doclint                                                                                                                                                                                                                                                | [#73](https://github.com/dheid/adocfmt/issues/73)                                                      |
| Common bug patterns, unused code, private methods that can be static, no default locale, no wildcard imports, no flag arguments, consistent overloads                                                                                   | Error Prone, default checks plus the opt-in checks listed with their reasons in the parent `pom.xml` (`MethodCanBeStatic`, `DefaultLocale`, `WildcardImport`, `BooleanParameter`, …); runs on JDK 21+                                                                              | [#75](https://github.com/dheid/adocfmt/issues/75), [#141](https://github.com/dheid/adocfmt/issues/141) |
| No `null` where the contract does not allow it                                                                                                                                                                                          | NullAway with JSpecify `@NullMarked` packages                                                                                                                                                                                                                                      | [#76](https://github.com/dheid/adocfmt/issues/76)                                                      |
| Naming conventions, no swallowed exceptions, exceptions not for control flow, cause kept, `try`-with-resources, no mutable static state, empty collections instead of `null`, parameter count and complexity limits, no duplicated code | PMD (candidates: `ClassNamingConventions`, `MethodNamingConventions`, `EmptyCatchBlock`, `ExceptionAsFlowControl`, `PreserveStackTrace`, `UseTryWithResources`, `MutableStaticState`, `ReturnEmptyCollectionRatherThanNull`, `ExcessiveParameterList`, `CognitiveComplexity`), CPD | [#78](https://github.com/dheid/adocfmt/issues/78)                                                      |
| One type per file, private instance fields, accessor naming, Lombok instead of hand-written accessors, constructors and `equals`/`hashCode`, AssertJ only, no `var`, non-private methods that can be static                             | Custom PMD rules (`OneTypePerFile`, `PrivateInstanceFields`, `AccessorNaming`, `UseLombokAccessor`, `UseLombokConstructor`, `UseLombokEquality`, `UseAssertJ`, `UseExplicitTypes`, `NonPrivateMethodCanBeStatic`)                                                                  | [#119](https://github.com/dheid/adocfmt/issues/119)                                                    |
| Bug patterns in the bytecode, security flaws                                                                                                                                                                                            | SpotBugs with Find Security Bugs, filter `config/spotbugs/exclude.xml`                                                                                                                                                                                                             | [#77](https://github.com/dheid/adocfmt/issues/77)                                                      |
| Public API boundary, no package cycles, `core` stays a library, narrow exception types                                                                                                                                                  | ArchUnit                                                                                                                                                                                                                                                                           | [#79](https://github.com/dheid/adocfmt/issues/79)                                                      |

## 10. Known deviations

- `AsciidocFormatterConfig` uses `@Value` (section 3). It is public API, so replacing it is a breaking change that
  needs the maintainer's approval ([AGENTS.md](../AGENTS.md) section 2); it stays until then.

