# Libraries

Every library that was evaluated, taken or rejected, with the reason, so that nobody evaluates it again without a new
one.

## Order of preference

1. A JDK API or language feature.
2. An established library: maintained, stable, widely used, compatible with Apache 2.0 and free of known
   vulnerabilities. A runtime dependency of `core` needs the maintainer's approval
   ([AGENTS.md](../AGENTS.md#2-strict-constraints--guardrails)).
3. Own code, with the reason in the pull request.

## Decisions

Add a row in the pull request that adds, replaces or rejects a dependency; analysis tools get theirs when they arrive.

<<<<<<< HEAD
|            Candidate            |          Decision           |                                                    Reason                                                     |
|---------------------------------|-----------------------------|---------------------------------------------------------------------------------------------------------------|
| ICU4J (`com.ibm.icu:icu4j`)     | Runtime, `core` and `cli`   | Charset detection and locale-aware title casing, which the JDK lacks.                                         |
| JSpecify (`org.jspecify`)       | Compile only, `core`, `cli` | Standard nullness annotations; not needed at runtime.                                                         |
| Lombok                          | Compile only                | Builder and other boilerplate without a runtime dependency.                                                   |
| picocli                         | Runtime, `cli`              | Option parsing, help and negatable switches; the JDK has no command line parser.                              |
| AsciidoctorJ                    | Test only                   | Reference renderer for the semantic equivalence tests.                                                        |
| JUnit Jupiter                   | Test only                   | Test framework.                                                                                               |
| AssertJ                         | Test only                   | Fluent assertions with readable failure messages.                                                             |
| NullAway                        | Build only                  | Nullness check of the `@NullMarked` packages, as an Error Prone plugin.                                       |
| extra-enforcer-rules (MojoHaus) | Build only                  | `enforceBytecodeVersion` guards the minimum Java version.                                                     |
| Guava                           | Rejected                    | `Objects.requireNonNull` and standard exceptions cover the preconditions; no new runtime dependency.          |
| JMH                             | Rejected for now            | The budgets concern milliseconds per document; a timed test without a new dependency is enough (PERFORMANCE). |
=================================================================================================================================================================================

|            Candidate            |         Decision          |                                                    Reason                                                     |
|---------------------------------|---------------------------|---------------------------------------------------------------------------------------------------------------|
| ICU4J (`com.ibm.icu:icu4j`)     | Runtime, `core` and `cli` | Charset detection and locale-aware title casing, which the JDK lacks.                                         |
| JSpecify (`org.jspecify`)       | Compile only, `core`      | Standard nullness annotations; not needed at runtime.                                                         |
| Lombok                          | Compile only              | Builder and other boilerplate without a runtime dependency.                                                   |
| picocli                         | Runtime, `cli`            | Option parsing, help and negatable switches; the JDK has no command line parser.                              |
| AsciidoctorJ                    | Test only                 | Reference renderer for the semantic equivalence tests.                                                        |
| JUnit Jupiter                   | Test only                 | Test framework.                                                                                               |
| AssertJ                         | Test only                 | Fluent assertions with readable failure messages.                                                             |
| Error Prone                     | Build only                | Finds bug patterns and enforces code rules while javac compiles; needs JDK 21+ to run.                        |
| NullAway                        | Build only                | Nullness check of the `@NullMarked` packages, as an Error Prone plugin.                                       |
| extra-enforcer-rules (MojoHaus) | Build only                | `enforceBytecodeVersion` guards the minimum Java version.                                                     |
| Guava                           | Rejected                  | `Objects.requireNonNull` and standard exceptions cover the preconditions; no new runtime dependency.          |
| JMH                             | Rejected for now          | The budgets concern milliseconds per document; a timed test without a new dependency is enough (PERFORMANCE). |

>>>>>>> build/error-prone

