package com.farmabook.farmAbook;

import com.farmabook.farmAbook.cultivation.dto.InvestmentWithWorkersDTO;
import com.farmabook.farmAbook.cultivation.entity.Investment;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.farmer.service.FarmerService;
import com.farmabook.farmAbook.identity.service.UserService;
import com.farmabook.farmAbook.land.entity.Parcel;
import com.farmabook.farmAbook.land.repository.ParcelRepository;
import com.farmabook.farmAbook.legacy.dto.CropDTO;
import com.farmabook.farmAbook.legacy.entity.Crop;
import com.farmabook.farmAbook.legacy.entity.ReturnEntry;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/** Keeps the feature modules separable. See "Module Structure" in CLAUDE.md. */
class ModuleStructureTest {

    private static final String BASE = "com.farmabook.farmAbook";
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages(BASE);

    /** The exceptions are known links to remove over time. Delete them as they are fixed; do not add new ones. */
    @Test
    void modulesHaveNoNewCircularDependencies() {
        slices().matching(BASE + ".(*)..").should().beFreeOfCycles()
                // identity -> farmer
                .ignoreDependency(UserService.class, Farmer.class)
                .ignoreDependency(UserService.class, FarmerRepository.class)
                .ignoreDependency(UserService.class, FarmerService.class)
                // farmer -> land
                .ignoreDependency(Farmer.class, Parcel.class)
                .ignoreDependency(FarmerService.class, Parcel.class)
                .ignoreDependency(FarmerService.class, ParcelRepository.class)
                // farmer -> cultivation
                .ignoreDependency(Farmer.class, Investment.class)
                // cultivation -> legacy
                .ignoreDependency(Investment.class, Crop.class)
                .ignoreDependency(Investment.class, ReturnEntry.class)
                .ignoreDependency(InvestmentWithWorkersDTO.class, CropDTO.class)
                .check(CLASSES);
    }

    @Test
    void commonDoesNotDependOnFeatureModules() {
        noClasses().that().resideInAPackage(BASE + ".common..")
                .should().dependOnClassesThat(
                        resideInAPackage(BASE + "..").and(resideOutsideOfPackage(BASE + ".common..")))
                .check(CLASSES);
    }
}
