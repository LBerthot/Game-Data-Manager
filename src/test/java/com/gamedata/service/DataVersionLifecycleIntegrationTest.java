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
 * End-to-end lifecycle: builds a fully interlinked Core 1.0, then exercises
 * copy/remap, fork, activation, deletion rules and context switching against
 * the real schema.
 */
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfig.class)
@Transactional
class DataVersionLifecycleIntegrationTest {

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
    private VersionContextService versionContextService;

    private DataVersion v1;

    @BeforeEach
    void setUp() {
        // TestConfig has no component scan — services are wired by hand, as in the migration test.
        versionContextService = new VersionContextService(appContextRepository, dataVersionRepository);
        var versionCopyService = new VersionCopyService(skillRepository, characteristicRepository, resourceTypeRepository,
                researchRepository, materialRepository, itemRepository, skillActionRepository, abilityRepository,
                linkRepository, distributionRepository);
        dataVersionService = new DataVersionService(dataVersionRepository, dataPackageRepository, versionDependencyRepository,
                versionCopyService, versionContextService, itemRepository, materialRepository, researchRepository,
                abilityRepository, skillRepository, characteristicRepository, resourceTypeRepository);

        var pkg = dataPackageRepository.save(DataPackage.builder().code("CORE").name("Core").type(PackageType.CORE).build());
        v1 = dataVersionRepository.save(DataVersion.builder().dataPackage(pkg).versionCode("1.0").versionNumber(1).build());

        var context = new AppContext();
        context.setId(AppContextRepository.ID_SINGLE_ROW);
        context.setActiveVersion(v1);
        appContextRepository.save(context);

        // A fully interlinked dataset in v1
        var skill = stamp(Skill.builder().code("COMBAT").name("Combat").color("#ff0000").build());
        var characteristic = stamp(Characteristic.builder().code("FOR").name("Force").color("#e74c3c").build());
        stamp(SkillCharacteristicLink.builder().skill(skill).characteristic(characteristic).weight(1.5).build(), linkRepository);

        var action = stamp(SkillAction.builder().code("STRIKE").name("Strike").skill(skill).build());
        stamp(ActionCharacteristicDistribution.builder().skillAction(action).characteristic(characteristic).percentage(80.0).build(), distributionRepository);
        stamp(Ability.builder().code("POWER").name("Power Strike").skill(skill).characteristic(characteristic).unlockLevel(10).build(), abilityRepository);
        stamp(Ability.builder().code("PASSIVE").name("Passive").unlockLevel(20).build(), abilityRepository); // no skill — must survive cascade purge

        var researchBase = stamp(Research.builder().code("BASIC").name("Basic").tier(1).skill(skill).build());
        var researchAdv = stamp(Research.builder().code("ADV").name("Advanced").tier(2).skill(skill).build());
        researchAdv.getPrerequisites().add(researchBase);
        researchRepository.save(researchAdv);

        var resourceType = stamp(ResourceType.builder().code("METAL").name("Metal").durability(100.0).weight(50.0).build());
        var material = stamp(Material.builder().code("IRON").name("Iron").tier(1).resourceType(resourceType).build());

        var item = stamp(Item.builder().code("SWORD").name("Sword").type("Weapon").tier(1).research(researchAdv).build());
        item.getMaterials().add(material);
        item.getResourceTypes().add(resourceType);
        itemRepository.save(item);

        entityManager.flush();
        entityManager.clear();
    }

    private <T extends VersionedEntity> T stamp(T entity) {
        entity.setVersion(v1);
        entityManager.persist(entity);
        return entity;
    }

    private <T extends VersionedEntity> void stamp(T entity, org.springframework.data.jpa.repository.JpaRepository<T, Long> repository) {
        entity.setVersion(v1);
        repository.save(entity);
    }

    // --- copy & remap ---

    @Test
    void create_shouldCopyEveryRowWithRemappedReferencesAndProvenance() {
        var v2 = dataVersionService.create(v1.getId(), "1.1", "second");
        entityManager.flush();
        entityManager.clear();

        assertThat(v2.getVersionNumber()).isEqualTo(2);
        assertThat(v2.getParentVersion().getId()).isEqualTo(v1.getId());

        // every table copied exactly once
        assertThat(skillRepository.findAllByVersionIdOrderByNameAsc(v2.getId())).hasSize(1);
        assertThat(characteristicRepository.findAllWithLinkedSkills(v2.getId())).hasSize(1);
        assertThat(linkRepository.findAllByVersionIdWithRelations(v2.getId())).hasSize(1);
        assertThat(skillActionRepository.findAllWithDistributions(v2.getId())).hasSize(1);
        assertThat(distributionRepository.findAllByVersionIdWithRelations(v2.getId())).hasSize(1);
        assertThat(abilityRepository.findAllWithSkill(v2.getId())).hasSize(2);
        assertThat(researchRepository.findAllWithSkill(v2.getId())).hasSize(2);
        assertThat(resourceTypeRepository.findAllWithMaterials(v2.getId())).hasSize(1);
        assertThat(materialRepository.findAllWithResourceType(v2.getId())).hasSize(1);
        assertThat(itemRepository.findAllWithRelations(v2.getId())).hasSize(1);

        // provenance points at the immediate source
        var copiedSkill = skillRepository.findAllByVersionIdOrderByNameAsc(v2.getId()).getFirst();
        assertThat(copiedSkill.getId()).isNotEqualTo(skillIdOf(v1));
        assertThat(copiedSkill.getOriginId()).isEqualTo(skillIdOf(v1));
        assertThat(copiedSkill.getOriginVersionId()).isEqualTo(v1.getId());
        assertThat(copiedSkill.isModifiedSinceParent()).isFalse();

        // references remapped to the copies, never to the originals
        var copiedLink = linkRepository.findAllByVersionIdWithRelations(v2.getId()).getFirst();
        assertThat(copiedLink.getSkill().getId()).isEqualTo(copiedSkill.getId());
        assertThat(copiedLink.getCharacteristic().getVersion().getId()).isEqualTo(v2.getId());

        var copiedAction = skillActionRepository.findAllWithDistributions(v2.getId()).getFirst();
        assertThat(copiedAction.getSkill().getId()).isEqualTo(copiedSkill.getId());
        var copiedDistribution = copiedAction.getDistributions().getFirst();
        assertThat(copiedDistribution.getCharacteristic().getVersion().getId()).isEqualTo(v2.getId());

        // research prerequisites rewired inside the copy
        var copiedAdv = researchRepository.findByCodeAndVersionId("ADV", v2.getId()).orElseThrow();
        entityManager.flush();
        var copiedAdvWithPrereqs = researchRepository.findByIdWithRelations(copiedAdv.getId()).orElseThrow();
        assertThat(copiedAdvWithPrereqs.getPrerequisites()).hasSize(1);
        assertThat(copiedAdvWithPrereqs.getPrerequisites().iterator().next().getVersion().getId()).isEqualTo(v2.getId());

        // item relations remapped
        var copiedItem = itemRepository.findAllWithRelations(v2.getId()).getFirst();
        assertThat(copiedItem.getResearch().getVersion().getId()).isEqualTo(v2.getId());
        assertThat(copiedItem.getMaterials()).allSatisfy(m -> assertThat(m.getVersion().getId()).isEqualTo(v2.getId()));
        assertThat(copiedItem.getResourceTypes()).allSatisfy(rt -> assertThat(rt.getVersion().getId()).isEqualTo(v2.getId()));
    }

    private Long skillIdOf(DataVersion version) {
        return skillRepository.findAllByVersionIdOrderByNameAsc(version.getId()).getFirst().getId();
    }

    @Test
    void create_shouldRejectDuplicateCodeInSamePackage() {
        assertThatThrownBy(() -> dataVersionService.create(v1.getId(), "1.0", "duplicate"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void create_withBlankCode_shouldThrow() {
        assertThatThrownBy(() -> dataVersionService.create(v1.getId(), "  ", "blank"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be empty");
    }

    @Test
    void editsInCopy_shouldNotAffectSource() {
        var v2 = dataVersionService.create(v1.getId(), "1.1", "second");
        entityManager.flush();
        entityManager.clear();

        var copiedSkill = skillRepository.findAllByVersionIdOrderByNameAsc(v2.getId()).getFirst();
        copiedSkill.setName("Combat Reborn");
        copiedSkill.markModifiedSinceParent();
        skillRepository.save(copiedSkill);
        entityManager.flush();
        entityManager.clear();

        var original = skillRepository.findAllByVersionIdOrderByNameAsc(v1.getId()).getFirst();
        assertThat(original.getName()).isEqualTo("Combat");
        assertThat(copiedSkill.isModifiedSinceParent()).isTrue();
    }

    // --- activation / editability ---

    @Test
    void olderVersion_shouldBeReadOnlyUntilActivated() {
        var v2 = dataVersionService.create(v1.getId(), "1.1", "second");
        entityManager.flush();
        entityManager.clear();

        assertThat(versionContextService.isEditable(reload(v1.getId()))).isFalse();
        assertThat(versionContextService.isEditable(reload(v2.getId()))).isTrue();

        dataVersionService.setActivated(v1.getId(), true);
        entityManager.flush();
        entityManager.clear();

        assertThat(versionContextService.isEditable(reload(v1.getId()))).isTrue();

        dataVersionService.setActivated(v1.getId(), false);
        entityManager.flush();
        entityManager.clear();

        assertThat(versionContextService.isEditable(reload(v1.getId()))).isFalse();
    }

    private DataVersion reload(Long id) {
        return dataVersionRepository.findById(id).orElseThrow();
    }

    // --- deletion ---

    @Test
    void delete_shouldRefuseVersionWithForks() {
        dataVersionService.create(v1.getId(), "1.1", "child");

        assertThatThrownBy(() -> dataVersionService.delete(v1.getId()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("forks");
    }

    @Test
    void delete_shouldRefuseLastVersionOfCore() {
        assertThatThrownBy(() -> dataVersionService.delete(v1.getId()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Core");
    }

    @Test
    void delete_shouldPurgeAllRowsAndAutoSwitchToParent() {
        var v2 = dataVersionService.create(v1.getId(), "1.1", "second");
        entityManager.flush();
        versionContextService.switchTo(v2.getId());
        entityManager.flush();
        entityManager.clear();

        var outcome = dataVersionService.delete(v2.getId());
        entityManager.flush();
        entityManager.clear();

        assertThat(outcome.packageDeleted()).isFalse();
        assertThat(dataVersionRepository.findById(v2.getId())).isEmpty();
        // every table of v2 purged
        assertThat(skillRepository.findAllByVersionIdOrderByNameAsc(v2.getId())).isEmpty();
        assertThat(linkRepository.findAllByVersionIdWithRelations(v2.getId())).isEmpty();
        assertThat(distributionRepository.findAllByVersionIdWithRelations(v2.getId())).isEmpty();
        assertThat(abilityRepository.findAllWithSkill(v2.getId())).isEmpty();
        assertThat(itemRepository.findAllWithRelations(v2.getId())).isEmpty();
        // v1 untouched, including the skill-less ability
        assertThat(abilityRepository.findAllWithSkill(v1.getId())).hasSize(2);
        assertThat(itemRepository.findAllWithRelations(v1.getId())).hasSize(1);
        // context fell back on the parent
        assertThat(versionContextService.getActiveVersionId()).isEqualTo(v1.getId());
    }

    @Test
    void delete_lastVersionOfNonCorePackage_shouldDeletePackage() {
        var modPkg = dataPackageRepository.save(DataPackage.builder().code("MODX").name("Mod X").type(PackageType.MOD).build());
        var modVersion = dataVersionRepository.save(DataVersion.builder().dataPackage(modPkg).versionCode("1.0").versionNumber(1).build());
        entityManager.flush();

        var outcome = dataVersionService.delete(modVersion.getId());
        entityManager.flush();

        assertThat(outcome.packageDeleted()).isTrue();
        assertThat(dataPackageRepository.findByCode("MODX")).isEmpty();
    }

    @Test
    void switchTo_shouldPersistAcrossReads() {
        var v2 = dataVersionService.create(v1.getId(), "1.1", "second");
        entityManager.flush();

        versionContextService.switchTo(v2.getId());
        entityManager.flush();
        entityManager.clear();

        assertThat(versionContextService.getActiveVersionId()).isEqualTo(v2.getId());
        assertThat(versionContextService.getActiveVersion().getVersionCode()).isEqualTo("1.1");
    }

    @Test
    void fork_fromOlderVersion_copiesOlderState() {
        var v2 = dataVersionService.create(v1.getId(), "1.1", "second");
        entityManager.flush();
        entityManager.clear();

        // rename the skill in 1.1, then fork 1.0: the fork must carry the original name
        var skillInV2 = skillRepository.findAllByVersionIdOrderByNameAsc(v2.getId()).getFirst();
        skillInV2.setName("Renamed");
        skillRepository.save(skillInV2);
        entityManager.flush();
        entityManager.clear();

        var fork = dataVersionService.create(v1.getId(), "1.0-fix", "fork from 1.0");
        entityManager.flush();
        entityManager.clear();

        assertThat(fork.getParentVersion().getId()).isEqualTo(v1.getId());
        assertThat(fork.getVersionNumber()).isEqualTo(3);
        var skillInFork = skillRepository.findAllByVersionIdOrderByNameAsc(fork.getId()).getFirst();
        assertThat(skillInFork.getName()).isEqualTo("Combat");
    }
}
