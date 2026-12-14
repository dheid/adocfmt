package org.drjekyll.adocfmt;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import org.drjekyll.adocfmt.internal.line.LineTransformer;
import org.drjekyll.adocfmt.internal.line.PerLineTransformer;

/** The architecture of {@code core}, described in AGENTS.md section 5. */
@AnalyzeClasses(packages = "org.drjekyll.adocfmt", importOptions = DoNotIncludeTests.class)
final class ArchitectureTest {

  private static final String INTERNAL = "org.drjekyll.adocfmt.internal..";
  private static final String LINE = "org.drjekyll.adocfmt.internal.line..";

  private ArchitectureTest() {}

  @ArchTest
  static void packagesAreFreeOfCycles(JavaClasses classes) {
    slices()
        .matching("org.drjekyll.adocfmt.(**)")
        .should()
        .beFreeOfCycles()
        .because("a cycle makes the packages one (AGENTS.md section 5)")
        .check(classes);
  }

  @ArchTest
  static void transformersDoNotDependOnTheFormatter(JavaClasses classes) {
    noClasses()
        .that()
        .resideInAPackage(INTERNAL)
        .should()
        .dependOnClassesThat()
        .areAssignableTo(AsciidocFormatter.class)
        .because("the formatter composes the transformers, not the other way round (AGENTS.md)")
        .check(classes);
  }

  @ArchTest
  static void coreWritesNothingToTheStandardStreams(JavaClasses classes) {
    NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS
        .because("core is a library; only the command line interface talks to the user (AGENTS.md)")
        .check(classes);
  }

  @ArchTest
  static void coreDoesNotStopTheJvm(JavaClasses classes) {
    noClasses()
        .should()
        .callMethod(System.class, "exit", int.class)
        .because("core is a library; the caller decides when the JVM ends (AGENTS.md)")
        .check(classes);
  }

  @ArchTest
  static void coreUsesOnlyItsRuntimeDependencies(JavaClasses classes) {
    classes()
        .should()
        .onlyDependOnClassesThat()
        .resideInAnyPackage(
            "java..", "com.ibm.icu..", "org.jspecify..", "lombok..", "org.drjekyll.adocfmt..")
        .because("core keeps its dependencies minimal (AGENTS.md section 2)")
        .check(classes);
  }

  @ArchTest
  static void coreDoesNotLog(JavaClasses classes) {
    noClasses()
        .should()
        .dependOnClassesThat()
        .resideInAPackage("java.util.logging..")
        .because("core is a library and reports through return values and exceptions (AGENTS.md)")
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

  @ArchTest
  static void lineTransformersLiveInTheLinePackage(JavaClasses classes) {
    classes()
        .that()
        .implement(LineTransformer.class)
        .should()
        .resideInAPackage(LINE)
        .because("new transformers follow the pattern of the existing ones (AGENTS.md section 5)")
        .check(classes);
  }

  @ArchTest
  static void classesOfTheLinePackageAreLineTransformers(JavaClasses classes) {
    classes()
        .that()
        .resideInAPackage(LINE)
        .and()
        .areNotInterfaces()
        .and()
        .doNotBelongToAnyOf(PerLineTransformer.class)
        .should()
        .implement(LineTransformer.class)
        .because("internal.line holds one LineTransformer per class (AGENTS.md section 5)")
        .check(classes);
  }
}
