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
A runtime dependency is shaded into `adocfmt.jar`: add its license to
[`THIRD-PARTY-NOTICES`](../cli/src/main/resources/META-INF/THIRD-PARTY-NOTICES), with its version as a property of the
parent POM, so that it follows the updates. Read the license text again when a library changes it.

|            Candidate            |          Decision           |                                                    Reason                                                     |
|---------------------------------|-----------------------------|---------------------------------------------------------------------------------------------------------------|
| ICU4J (`com.ibm.icu:icu4j`)     | Runtime, `core` and `cli`   | Charset detection and locale-aware title casing, which the JDK lacks.                                         |
| JSpecify (`org.jspecify`)       | Compile only, `core`, `cli` | Standard nullness annotations; not needed at runtime.                                                         |
| Lombok                          | Compile only                | Builder and other boilerplate without a runtime dependency.                                                   |
| picocli                         | Runtime, `cli`              | Option parsing, help and negatable switches; the JDK has no command line parser.                              |
| picocli-codegen                 | Build only, `cli`           | `ManPageGenerator` writes the man page from the picocli model; `provided` scope keeps it out of the jar.      |
| AsciidoctorJ                    | Test only                   | Reference renderer for the semantic equivalence tests.                                                        |
| JUnit Jupiter                   | Test only                   | Test framework.                                                                                               |
| AssertJ                         | Test only                   | Fluent assertions with readable failure messages.                                                             |
| Error Prone                     | Build only                  | Finds bug patterns and enforces code rules while javac compiles; needs JDK 21+ to run.                        |
| NullAway                        | Build only                  | Nullness check of the `@NullMarked` packages, as an Error Prone plugin.                                       |
| SpotBugs, Find Security Bugs    | Build only                  | Bytecode analysis with security checks; findings in code scanning.                                            |
| japicmp                         | Build only                  | Compares the public API of `core` with the latest release.                                                    |
| ArchUnit                        | Test only                   | Keeps package boundaries, cycles and the library role of `core` as tests.                                     |
| PMD and CPD                     | Build only                  | Design rules, the project's own XPath rules and duplicated code; findings in code scanning.                   |
| extra-enforcer-rules (MojoHaus) | Build only                  | `enforceBytecodeVersion` guards the minimum Java version.                                                     |
| CycloneDX Maven plugin          | Build only                  | Writes the SBOM of each release; Lombok and JSpecify stay out of it.                                          |
| TOML parser (such as tomlj)     | Rejected                    | `java.util.Properties` reads the flat `key = value` configuration files without a new runtime dependency.     |
| Guava                           | Rejected                    | `Objects.requireNonNull` and standard exceptions cover the preconditions; no new runtime dependency.          |
| JMH                             | Rejected for now            | The budgets concern milliseconds per document; a timed test without a new dependency is enough (PERFORMANCE). |

