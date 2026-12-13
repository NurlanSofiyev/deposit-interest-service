package org.ikigaidigital;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Checks that dependencies point inwards: adapters -> application -> domain.
 */
class ArchitectureTest {

    private static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.ikigaidigital");

    @Test
    void theDomainDependsOnlyOnTheJdk() {
        classes().that().resideInAPackage("org.ikigaidigital")
                .should().onlyDependOnClassesThat().resideInAnyPackage("org.ikigaidigital", "java..")
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void theApplicationLayerDoesNotDependOnAdaptersOrWiring() {
        noClasses().that().resideInAPackage("org.ikigaidigital.application..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("org.ikigaidigital.adapter..", "org.ikigaidigital.bootstrap..")
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void inboundAndOutboundAdaptersDoNotDependOnEachOther() {
        noClasses().that().resideInAPackage("org.ikigaidigital.adapter.in..")
                .should().dependOnClassesThat().resideInAPackage("org.ikigaidigital.adapter.out..")
                .check(PRODUCTION_CLASSES);
        noClasses().that().resideInAPackage("org.ikigaidigital.adapter.out..")
                .should().dependOnClassesThat().resideInAPackage("org.ikigaidigital.adapter.in..")
                .check(PRODUCTION_CLASSES);
    }
}
