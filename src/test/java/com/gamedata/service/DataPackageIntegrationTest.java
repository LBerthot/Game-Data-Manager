package com.gamedata.service;

import com.gamedata.config.TestConfig;
import com.gamedata.domain.entity.*;
import com.gamedata.persistence.repository.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Package creation with dependencies: multi-source copy in priority order,
 * first-one-wins deduplication, reference remapping onto winning copies,
 * cascade through mods, dependency cycle detection and package deletion.
 */
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfig.class)
@Transactional
class DataPackageIntegrationTest {

    @Autowired private DataPackageRepository dataPackageRepository;
    @Autowired private DataVersionRepository dataVersionRepository;
    @Autowired private AppContextRepository appContextRepository;
    @Autowired private VersionDependencyRepository versionDependencyRepository;
    @Autowired private SkillRepository skillRepository;
    @Autowired private CharacteristicRepository characteristicRepository;
    @Autowired private SkillCharacteristicLinkRepository linkRepository;
    @Autowired private SkillActionRepository skillActionRepository;
    @Autowired private ActionCharacteristicDistributionRepository distributionRepository;
    @Autowired private AbilityRepository abilityRepository;
    @Autowired private ResearchRepository researchRepository;
    @Autowired private ResourceTypeRepository resourceTypeRepository;
    @Autowired private MaterialRepository materialRepository;
    @Autowired private ItemRepository itemRepository;
    @Autowired private EntityManager entityManager;

    private DataVersionService dataVersionService;
    private DataPackageService dataPackageService;
    private VersionContextService versionContextService;

    private DataVersion coreV1;
    private Skill coreSkill;
    private Material coreIron;

    @BeforeEach
    void setUp() {
        versionContextService = new VersionContextService(appContextRepository, dataVersionRepository);
        var versionCopyService = new VersionCopyService(skillRepository, characteristicRepository, resourceTypeRepository,
                researchRepository, materialRepository, itemRepository, skillActionRepository, abilityRepository,
                linkRepository, distributionRepository);
        dataVersionService = new DataVersionService(dataVersionRepository, dataPackageRepository, versionDependencyRepository,
                versionCopyService, versionContextService, entityManager);
        dataPackageService = new DataPackageService(dataPackageRepository, dataVersionRepository, versionDependencyRepository, versionCopyService);

        var corePkg = dataPackageRepository.save(DataPackage.builder().code("CORE").name("Core").type(PackageType.CORE).build());
        coreV1 = dataVersionRepository.save(DataVersion.builder().dataPackage(corePkg).versionCode("1.0").versionNumber(1).build());

        var context = new AppContext();
        context.setId(AppContextRepository.ID_SINGLE_ROW);
        context.setActiveVersion(coreV1);
        appContextRepository.save(context);

        var characteristic = stamp(Characteristic.builder().code("FOR").name("Force").color("#e74c3c").build(), coreV1);
        coreSkill = stamp(Skill.builder().code("COMBAT").name("Combat").color("#ff0000").build(), coreV1);
        stamp(SkillCharacteristicLink.builder().skill(coreSkill).characteristic(characteristic).weight(1.5).build(), coreV1, linkRepository);
        var resourceType = stamp(ResourceType.builder().code("METAL").name("Metal").durability(100.0).build(), coreV1);
        coreIron = stamp(Material.builder().code("IRON").name("Iron").tier(1).resourceType(resourceType).build(), coreV1);

        entityManager.flush();
        entityManager.clear();
    }

    private <T extends VersionedEntity> T stamp(T entity, DataVersion version) {
        entity.setVersion(version);
        entityManager.persist(entity);
        return entity;
    }

    private <T extends VersionedEntity> void stamp(T entity, DataVersion version, org.springframework.data.jpa.repository.JpaRepository<T, Long> repository) {
        entity.setVersion(version);
        repository.save(entity);
    }

    private DataVersion createMod(String code, List<Long> depIds) {
        return dataPackageService.create(code, code.concat(" name"), PackageType.MOD, null, coreV1.getId(), depIds).initialVersion();
    }

    // --- creation & copy ---

    @Test
    void create_shouldCopyCoreRowsAndRecordDependency() {
        var outcome = dataPackageService.create("MODM", "Mod M", PackageType.MOD, "desc", coreV1.getId(), List.of());
        entityManager.flush();
        entityManager.clear();

        var modVersion = outcome.initialVersion();
        assertThat(modVersion.getVersionCode()).isEqualTo("1.0");
        assertThat(modVersion.getVersionNumber()).isEqualTo(1);
        assertThat(modVersion.getParentVersion()).isNull();

        // every core row copied, provenance pointing at the core rows
        var skills = skillRepository.findAllByVersionIdOrderByNameAsc(modVersion.getId());
        assertThat(skills).hasSize(1);
        assertThat(skills.get(0).getOriginId()).isEqualTo(coreSkill.getId());
        assertThat(skills.get(0).getOriginVersionId()).isEqualTo(coreV1.getId());
        assertThat(skills.get(0).isModifiedSinceParent()).isFalse();
        assertThat(linkRepository.findAllByVersionIdWithRelations(modVersion.getId())).hasSize(1);
        assertThat(materialRepository.findAllWithResourceType(modVersion.getId())).hasSize(1);

        // dependency recorded on the core layer
        var dependencies = versionDependencyRepository.findByVersionId(modVersion.getId());
        assertThat(dependencies).hasSize(1);
        assertThat(dependencies.get(0).getDependsOnVersion().getId()).isEqualTo(coreV1.getId());
        assertThat(dependencies.get(0).getPriority()).isEqualTo(0);
    }

    @Test
    void create_shouldRejectCoreTypeAndDuplicateCodeAndBlankFields() {
        assertThatThrownBy(() -> dataPackageService.create("X", "x", PackageType.CORE, null, coreV1.getId(), List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Core");
        assertThatThrownBy(() -> dataPackageService.create("CORE", "x", PackageType.MOD, null, coreV1.getId(), List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("already exists");
        assertThatThrownBy(() -> dataPackageService.create(" ", "x", PackageType.MOD, null, coreV1.getId(), List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("empty");
    }

    @Test
    void create_shouldRejectNonCoreVersionAsCoreLayerAndDuplicateDepPackages() {
        var modM = createMod("MODM", List.of());
        entityManager.flush();

        // a mod version cannot pose as the core layer
        assertThatThrownBy(() -> dataPackageService.create("MODN", "n", PackageType.MOD, null, modM.getId(), List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Core package");
        // the core does not belong in the dependency list
        assertThatThrownBy(() -> dataPackageService.create("MODN", "n", PackageType.MOD, null, coreV1.getId(), List.of(coreV1.getId())))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("separately");
    }

    @Test
    void create_shouldCascadeRowsThroughModChain() {
        // Mod M on core, with a row of its own
        var modM = createMod("MODM", List.of());
        var modMSkill = skillRepository.findAllByVersionIdOrderByNameAsc(modM.getId()).get(0);
        stamp(Skill.builder().code("MAGIC").name("Magic").build(), modM);
        entityManager.flush();
        entityManager.clear();

        // Mod N depends on Mod M only — core content cascades through it
        var modN = dataPackageService.create("MODN", "Mod N", PackageType.MOD, null, coreV1.getId(), List.of(modM.getId())).initialVersion();
        entityManager.flush();
        entityManager.clear();

        var skills = skillRepository.findAllByVersionIdOrderByNameAsc(modN.getId());
        assertThat(skills).extracting(Skill::getCode).containsExactlyInAnyOrder("COMBAT", "MAGIC");
        // provenance points at the immediate source: Mod M's rows, not the core's
        var combat = skills.stream().filter(s -> s.getCode().equals("COMBAT")).findFirst().orElseThrow();
        assertThat(combat.getOriginId()).isEqualTo(modMSkill.getId());
        assertThat(combat.getOriginVersionId()).isEqualTo(modM.getId());

        // dependencies: Mod M first, core layer second
        var dependencies = versionDependencyRepository.findByVersionId(modN.getId());
        assertThat(dependencies).hasSize(2);
        assertThat(dependencies.stream().filter(d -> d.getPriority() == 0).findFirst().orElseThrow().getDependsOnVersion().getId())
                .isEqualTo(modM.getId());
        assertThat(dependencies.stream().filter(d -> d.getPriority() == 1).findFirst().orElseThrow().getDependsOnVersion().getId())
                .isEqualTo(coreV1.getId());
    }

    // --- multi-source dedupe & conflicts ---

    /** Mods M and P both derive from core; M renames the Combat skill — a divergent modification. */
    private record TwoMods(DataVersion modM, DataVersion modP, Skill skillInM, Skill skillInP) {}

    private TwoMods twoModsWithConflict() {
        var modM = createMod("MODM", List.of());
        var modP = createMod("MODP", List.of());
        var skillInM = skillRepository.findAllByVersionIdOrderByNameAsc(modM.getId()).get(0);
        skillInM.setName("Combat remastered");
        skillInM.markModifiedSinceParent();
        skillRepository.save(skillInM);
        var skillInP = skillRepository.findAllByVersionIdOrderByNameAsc(modP.getId()).get(0);
        entityManager.flush();
        entityManager.clear();
        return new TwoMods(modM, modP, skillInM, skillInP);
    }

    @Test
    void copy_multiDep_firstDeclaredWinsAndConflictIsReported() {
        var mods = twoModsWithConflict();

        var conflicts = dataPackageService.analyzeConflicts(coreV1.getId(), List.of(mods.modM().getId(), mods.modP().getId()));
        assertThat(conflicts).hasSize(1);
        var conflict = conflicts.get(0);
        assertThat(conflict.entityType()).isEqualTo("skill");
        assertThat(conflict.code()).isEqualTo("COMBAT");
        assertThat(conflict.keptVersionLabel()).isEqualTo("MODM 1.0");
        assertThat(conflict.droppedVersionLabel()).isEqualTo("MODP 1.0");

        var modN = dataPackageService.create("MODN", "Mod N", PackageType.MOD, null, coreV1.getId(),
                List.of(mods.modM().getId(), mods.modP().getId())).initialVersion();
        entityManager.flush();
        entityManager.clear();

        // one single Combat row, copied from Mod M — the first declared
        var skills = skillRepository.findAllByVersionIdOrderByNameAsc(modN.getId());
        assertThat(skills).hasSize(1);
        assertThat(skills.get(0).getName()).isEqualTo("Combat remastered");
        assertThat(skills.get(0).getOriginId()).isEqualTo(mods.skillInM().getId());
    }

    @Test
    void copy_multiDep_reverseOrderFlipsTheWinner() {
        var mods = twoModsWithConflict();

        // P declared first this time: its unmodified copy wins — still a conflict since M diverged
        var modN = dataPackageService.create("MODN", "Mod N", PackageType.MOD, null, coreV1.getId(),
                List.of(mods.modP().getId(), mods.modM().getId())).initialVersion();
        entityManager.flush();
        entityManager.clear();

        var skills = skillRepository.findAllByVersionIdOrderByNameAsc(modN.getId());
        assertThat(skills).hasSize(1);
        assertThat(skills.get(0).getName()).isEqualTo("Combat");
        assertThat(skills.get(0).getOriginId()).isEqualTo(mods.skillInP().getId());
    }

    @Test
    void copy_multiDep_unmodifiedDuplicatesAreNotReported() {
        var modM = createMod("MODM", List.of());
        var modP = createMod("MODP", List.of());
        entityManager.flush();

        // identical copies of the same core rows — dedupe must stay silent
        var conflicts = dataPackageService.analyzeConflicts(coreV1.getId(), List.of(modM.getId(), modP.getId()));
        assertThat(conflicts).isEmpty();

        var modN = dataPackageService.create("MODN", "Mod N", PackageType.MOD, null, coreV1.getId(),
                List.of(modM.getId(), modP.getId())).initialVersion();
        entityManager.flush();
        entityManager.clear();

        // still exactly one copy of each row — dedupe happened even without divergence
        assertThat(skillRepository.findAllByVersionIdOrderByNameAsc(modN.getId())).hasSize(1);
        assertThat(materialRepository.findAllWithResourceType(modN.getId())).hasSize(1);
        assertThat(linkRepository.findAllByVersionIdWithRelations(modN.getId())).hasSize(1);
    }

    @Test
    void copy_multiDep_referencesResolveToTheWinningCopy() {
        var mods = twoModsWithConflict();
        // an item original to P, referencing the iron material present in both mods
        var itemInP = Item.builder().code("SWORD").name("Sword").type("Weapon").tier(1).build();
        stamp(itemInP, mods.modP());
        var ironInP = materialRepository.findAllWithResourceType(mods.modP().getId()).get(0);
        itemInP.getMaterials().add(ironInP);
        itemRepository.save(itemInP);
        var ironInM = materialRepository.findAllWithResourceType(mods.modM().getId()).get(0);
        entityManager.flush();
        entityManager.clear();

        var modN = dataPackageService.create("MODN", "Mod N", PackageType.MOD, null, coreV1.getId(),
                List.of(mods.modM().getId(), mods.modP().getId())).initialVersion();
        entityManager.flush();
        entityManager.clear();

        var items = itemRepository.findAllWithRelations(modN.getId());
        assertThat(items).hasSize(1);
        // the item comes from P, but its material reference converged onto M's winning copy
        var copiedIron = items.get(0).getMaterials().iterator().next();
        assertThat(copiedIron.getOriginId()).isEqualTo(ironInM.getId());
    }

    @Test
    void copy_multiDep_originalRowsWithSameCodeAreReported() {
        var modM = createMod("MODM", List.of());
        var modP = createMod("MODP", List.of());
        // same code created independently in both mods — no lineage link at all
        stamp(Skill.builder().code("MAGIC").name("Magic of M").build(), modM);
        stamp(Skill.builder().code("MAGIC").name("Magic of P").build(), modP);
        entityManager.flush();

        var conflicts = dataPackageService.analyzeConflicts(coreV1.getId(), List.of(modM.getId(), modP.getId()));
        assertThat(conflicts).anyMatch(c -> c.entityType().equals("skill") && c.code().equals("MAGIC"));
    }

    @Test
    void copy_modOverridingCoreIsNotReportedAsConflict() {
        // a mod reshaping core content is its normal purpose — never a conflict
        var modM = createMod("MODM", List.of());
        var skillInM = skillRepository.findAllByVersionIdOrderByNameAsc(modM.getId()).get(0);
        skillInM.setName("Combat remastered");
        skillInM.markModifiedSinceParent();
        skillRepository.save(skillInM);
        entityManager.flush();

        var conflicts = dataPackageService.analyzeConflicts(coreV1.getId(), List.of(modM.getId()));
        assertThat(conflicts).isEmpty();

        // and the copy itself stays silent too — while still applying the mod's version
        var modN = dataPackageService.create("MODN", "Mod N", PackageType.MOD, null, coreV1.getId(), List.of(modM.getId()));
        assertThat(modN.conflicts()).isEmpty();
        assertThat(skillRepository.findAllByVersionIdOrderByNameAsc(modN.initialVersion().getId()).get(0).getName())
                .isEqualTo("Combat remastered");
    }

    // --- dependency management ---

    @Test
    void addDependency_shouldRejectCycles() {
        var modM = createMod("MODM", List.of());
        var modN = dataPackageService.create("MODN", "Mod N", PackageType.MOD, null, coreV1.getId(), List.of(modM.getId())).initialVersion();
        entityManager.flush();

        // direct cycle: M depending on N while N already depends on M
        assertThatThrownBy(() -> dataVersionService.addDependency(modM.getId(), modN.getId(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cycle");
        // self-dependency
        assertThatThrownBy(() -> dataVersionService.addDependency(modM.getId(), modM.getId(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("itself");
    }

    @Test
    void addDependency_shouldRejectTransitiveCycles() {
        var modM = createMod("MODM", List.of());
        var modN = dataPackageService.create("MODN", "Mod N", PackageType.MOD, null, coreV1.getId(), List.of(modM.getId())).initialVersion();
        var modO = dataPackageService.create("MODO", "Mod O", PackageType.MOD, null, coreV1.getId(), List.of(modN.getId())).initialVersion();
        entityManager.flush();

        // transitive: O depends on N depends on M — M depending on O closes the loop
        assertThatThrownBy(() -> dataVersionService.addDependency(modM.getId(), modO.getId(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cycle");
    }

    @Test
    void addDependency_shouldRejectOwnPackageAndDuplicatePackage() {
        var modM = createMod("MODM", List.of());
        var modP = createMod("MODP", List.of());
        var modM11 = dataVersionService.create(modM.getId(), "1.1", null);
        entityManager.flush();

        // own package
        assertThatThrownBy(() -> dataVersionService.addDependency(modM11.getId(), modM.getId(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("own package");
        // modM 1.1 inherited the core dependency — adding another core version impossible for now,
        // but adding P is fine, adding P twice is not
        dataVersionService.addDependency(modM11.getId(), modP.getId(), "need it");
        entityManager.flush();
        assertThatThrownBy(() -> dataVersionService.addDependency(modM11.getId(), modP.getId(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("already a dependency");
    }

    @Test
    void addDependency_shouldInsertBeforeTheCoreLayer() {
        var modM = createMod("MODM", List.of());
        var modP = createMod("MODP", List.of());
        entityManager.flush();

        // modM currently depends on core only (priority 0) — P must slip in front
        dataVersionService.addDependency(modM.getId(), modP.getId(), null);
        entityManager.flush();
        entityManager.clear();

        var dependencies = versionDependencyRepository.findByVersionId(modM.getId());
        assertThat(dependencies).hasSize(2);
        var byPriority0 = dependencies.stream().filter(d -> d.getPriority() == 0).findFirst().orElseThrow();
        var byPriority1 = dependencies.stream().filter(d -> d.getPriority() == 1).findFirst().orElseThrow();
        assertThat(byPriority0.getDependsOnVersion().getDataPackage().getCode()).isEqualTo("MODP");
        assertThat(byPriority1.getDependsOnVersion().getDataPackage().getCode()).isEqualTo("CORE");
    }

    @Test
    void removeDependency_shouldProtectTheCoreLayer() {
        var modM = createMod("MODM", List.of());
        var modP = createMod("MODP", List.of());
        dataVersionService.addDependency(modM.getId(), modP.getId(), null);
        entityManager.flush();

        var dependencies = versionDependencyRepository.findByVersionId(modM.getId());
        var coreDep = dependencies.stream().filter(d -> d.getDependsOnVersion().getId().equals(coreV1.getId())).findFirst().orElseThrow();
        var modDep = dependencies.stream().filter(d -> !d.getDependsOnVersion().getId().equals(coreV1.getId())).findFirst().orElseThrow();

        assertThatThrownBy(() -> dataVersionService.removeDependency(coreDep.getId()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Core");

        // removing a mod dependency is fine
        dataVersionService.removeDependency(modDep.getId());
        entityManager.flush();
        assertThat(versionDependencyRepository.findByVersionId(modM.getId())).hasSize(1);
    }

    // --- type layering ---

    @Test
    void create_dlcCannotDependOnMod() {
        var modM = createMod("MODM", List.of());
        entityManager.flush();

        assertThatThrownBy(() -> dataPackageService.create("DLC1", "Dlc", PackageType.DLC, null, coreV1.getId(), List.of(modM.getId())))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("DLC cannot depend on a MOD");
    }

    @Test
    void create_modCanDependOnDlcAndDlcOnDlc() {
        var dlcA = dataPackageService.create("DLCA", "Dlc A", PackageType.DLC, null, coreV1.getId(), List.of()).initialVersion();
        entityManager.flush();

        // DLC on DLC: same tier is fine
        var dlcB = dataPackageService.create("DLCB", "Dlc B", PackageType.DLC, null, coreV1.getId(), List.of(dlcA.getId())).initialVersion();
        // MOD on DLC: lower tier is fine
        var modM = dataPackageService.create("MODM", "Mod M", PackageType.MOD, null, coreV1.getId(), List.of(dlcA.getId())).initialVersion();
        entityManager.flush();

        assertThat(versionDependencyRepository.findByVersionId(dlcB.getId())).hasSize(2);
        assertThat(versionDependencyRepository.findByVersionId(modM.getId())).hasSize(2);
    }

    @Test
    void addDependency_dlcCannotDependOnMod() {
        var dlcA = dataPackageService.create("DLCA", "Dlc A", PackageType.DLC, null, coreV1.getId(), List.of()).initialVersion();
        var modM = createMod("MODM", List.of());
        entityManager.flush();

        assertThatThrownBy(() -> dataVersionService.addDependency(dlcA.getId(), modM.getId(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("DLC cannot depend on a MOD");
        // but a mod can depend on the DLC
        dataVersionService.addDependency(modM.getId(), dlcA.getId(), null);
    }

    // --- deletion with real dependencies ---

    @Test
    void delete_shouldBlockDependedUponVersionThenCascade() {
        var modM = createMod("MODM", List.of());
        var modN = dataPackageService.create("MODN", "Mod N", PackageType.MOD, null, coreV1.getId(), List.of(modM.getId())).initialVersion();
        entityManager.flush();

        // M cannot go while N depends on it
        assertThatThrownBy(() -> dataVersionService.delete(modM.getId()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("depended upon");

        // deleting N (its package's last version) removes the package, then M becomes deletable
        var outcomeN = dataVersionService.delete(modN.getId());
        assertThat(outcomeN.packageDeleted()).isTrue();
        assertThat(dataPackageRepository.findByCode("MODN")).isEmpty();

        var outcomeM = dataVersionService.delete(modM.getId());
        assertThat(outcomeM.packageDeleted()).isTrue();
        assertThat(dataPackageRepository.findByCode("MODM")).isEmpty();
        // core is untouched
        assertThat(dataPackageRepository.findByCode("CORE")).isPresent();
    }
}
