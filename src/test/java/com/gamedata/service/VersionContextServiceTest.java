package com.gamedata.service;

import com.gamedata.domain.entity.AppContext;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.domain.entity.Item;
import com.gamedata.persistence.repository.AppContextRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VersionContextServiceTest {

    @Mock
    private AppContextRepository appContextRepository;

    private VersionContextService versionContextService;

    @BeforeEach
    void setUp() {
        versionContextService = new VersionContextService(appContextRepository);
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
}
