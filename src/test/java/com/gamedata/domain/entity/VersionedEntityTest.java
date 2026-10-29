package com.gamedata.domain.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VersionedEntityTest {

    @Test
    void markModifiedSinceParent_shouldOnlyFlagCopiedRows() {
        var item = Item.builder().code("SWORD").name("Sword").type("Weapon").tier(1).build();

        item.markModifiedSinceParent();
        assertThat(item.isModifiedSinceParent()).isFalse();

        item.setOriginId(42L);
        item.setOriginVersionId(7L);
        item.markModifiedSinceParent();
        assertThat(item.isModifiedSinceParent()).isTrue();
    }

    @Test
    void markModifiedSinceParent_shouldStayTrueOnceSet() {
        var item = Item.builder().code("SWORD").name("Sword").type("Weapon").tier(1).build();
        item.setOriginId(42L);
        item.setModifiedSinceParent(true);

        item.markModifiedSinceParent();

        assertThat(item.isModifiedSinceParent()).isTrue();
    }
}
