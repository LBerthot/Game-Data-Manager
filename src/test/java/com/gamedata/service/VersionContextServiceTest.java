package com.gamedata.service;

import com.gamedata.domain.entity.AppContext;
import com.gamedata.domain.entity.DataPackage;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.domain.entity.Item;
import com.gamedata.domain.entity.PackageType;
import com.gamedata.persistence.repository.AppContextRepository;
import com.gamedata.persistence.repository.DataVersionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VersionContextServiceTest {

    @Mock
    private AppContextRepository appContextRepository;

    @Mock
    private DataVersionRepository dataVersionRepository;

    private VersionContextService versionContextService;

    @BeforeEach
    void setUp() {
        versionContextService = new VersionContextService(appContextRepository, dataVersionRepository);
    }

    private AppContext contextWith(DataVersion version) {
        var context = new AppContext();
        context.setId(1L);
        context.setActiveVersion(version);
        return context;
    }

    private DataVersion version(Long id, String code, int number, boolean activated) {
        var pkg = DataPackage.builder().id(1L).code("CORE").name("Core").type(PackageType.CORE).build();
        return DataVersion.builder().id(id).dataPackage(pkg).versionCode(code).versionNumber(number).activated(activated).build();
    }

    @Test
    void getActiveVersion_shouldReturnPersistedVersion() {
        var version = DataVersion.builder().id(1L).versionCode("1.0").versionNumber(1).build();
        var context = new AppContext();
        context.setId(1L);
        context.setActiveVersion(version);

        when(appContextRepository.findByIdWithActiveVersion(1L)).thenReturn(Optional.of(context));

        assertThat(versionContextService.getActiveVersion()).isSameAs(version);
        assertThat(versionContextService.getActiveVersionId()).isEqualTo(1L);
    }

    @Test
    void getActiveVersion_withNoContext_shouldThrow() {
        when(appContextRepository.findByIdWithActiveVersion(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> versionContextService.getActiveVersion())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No active version");
    }

    @Test
    void stampNew_shouldSetVersionAndFreshFlags() {
        var version = DataVersion.builder().id(1L).versionCode("1.0").versionNumber(1).build();
        var context = new AppContext();
        context.setActiveVersion(version);

        when(appContextRepository.findByIdWithActiveVersion(1L)).thenReturn(Optional.of(context));

        var item = Item.builder().code("SWORD").name("Sword").type("Weapon").tier(1).build();
        versionContextService.stampNew(item);

        assertThat(item.getVersion()).isSameAs(version);
        assertThat(item.getOriginId()).isNull();
        assertThat(item.getOriginVersionId()).isNull();
        assertThat(item.isModifiedSinceParent()).isFalse();
    }

    // --- switch ---

    @Test
    void switchTo_shouldPersistNewActiveVersion() {
        var version = version(2L, "1.1", 2, false);
        var context = contextWith(version(1L, "1.0", 1, false));

        when(dataVersionRepository.findById(2L)).thenReturn(Optional.of(version));
        when(appContextRepository.findById(1L)).thenReturn(Optional.of(context));

        versionContextService.switchTo(2L);

        assertThat(context.getActiveVersion()).isSameAs(version);
        verify(appContextRepository).save(context);
    }

    @Test
    void switchTo_withUnknownVersion_shouldThrow() {
        when(dataVersionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> versionContextService.switchTo(99L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Version not found");
    }

    // --- editability ---

    @Test
    void isEditable_shouldBeTrueForLatestVersionOfPackage() {
        var latest = version(2L, "1.1", 2, false);
        when(dataVersionRepository.findLatestByPackageId(1L)).thenReturn(Optional.of(latest));

        assertThat(versionContextService.isEditable(latest)).isTrue();
    }

    @Test
    void isEditable_shouldBeFalseForOlderNonActivatedVersion() {
        var older = version(1L, "1.0", 1, false);
        var latest = version(2L, "1.1", 2, false);
        when(dataVersionRepository.findLatestByPackageId(1L)).thenReturn(Optional.of(latest));

        assertThat(versionContextService.isEditable(older)).isFalse();
    }

    @Test
    void isEditable_shouldBeTrueForOlderActivatedVersion() {
        var older = version(1L, "1.0", 1, true);

        assertThat(versionContextService.isEditable(older)).isTrue();
    }

    @Test
    void assertActiveVersionEditable_shouldThrowWhenReadOnly() {
        var older = version(1L, "1.0", 1, false);
        var latest = version(2L, "1.1", 2, false);
        when(appContextRepository.findByIdWithActiveVersion(1L)).thenReturn(Optional.of(contextWith(older)));
        when(dataVersionRepository.findLatestByPackageId(1L)).thenReturn(Optional.of(latest));

        assertThatThrownBy(() -> versionContextService.assertActiveVersionEditable())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("read-only");
    }

    @Test
    void assertActiveVersionEditable_shouldPassWhenEditable() {
        var latest = version(2L, "1.1", 2, false);
        when(appContextRepository.findByIdWithActiveVersion(1L)).thenReturn(Optional.of(contextWith(latest)));
        when(dataVersionRepository.findLatestByPackageId(1L)).thenReturn(Optional.of(latest));

        assertThatCode(() -> versionContextService.assertActiveVersionEditable()).doesNotThrowAnyException();
    }
}
