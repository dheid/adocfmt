package org.drjekyll.adocfmt.cli;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;

/** The architecture of {@code cli}, described in AGENTS.md section 5. */
@AnalyzeClasses(packages = "org.drjekyll.adocfmt.cli", importOptions = DoNotIncludeTests.class)
final class ArchitectureTest {

  private ArchitectureTest() {}

  @ArchTest
  static void usesOnlyThePublicApiOfCore(JavaClasses classes) {
    noClasses()
        .should()
        .dependOnClassesThat()
        .resideInAPackage("org.drjekyll.adocfmt.internal..")
        .because("only the root package of core is public API (AGENTS.md section 5)")
        .check(classes);
  }

  @ArchTest
  static void exceptionsAreNamedExceptionAndExtendException(JavaClasses classes) {
    classes()
        .that()
        .areAssignableTo(Throwable.class)
        .should()
        .beAssignableTo(Exception.class)
        .andShould()
        .haveSimpleNameEndingWith("Exception")
        .because("callers catch narrow, recognisable types (docs/code-quality.md)")
        .check(classes);
  }
}
