package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/**
 * Base of every business row: each lives inside exactly one {@link DataVersion}.
 * Provenance fields point to the immediate copy source and are written once at
 * creation — updates must never rewrite them.
 * Columns stay nullable in the schema because hbm2ddl=update cannot add
 * NOT NULL columns to populated tables; the migration backfills them and the
 * services keep them mandatory at creation.
 */
@MappedSuperclass
@Getter
@Setter
public abstract class VersionedEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "version_id")
    private DataVersion version;

    @Column(name = "origin_id")
    private Long originId;

    @Column(name = "origin_version_id")
    private Long originVersionId;

    @Column(name = "modified_since_parent")
    private boolean modifiedSinceParent = false;

    /** Copied rows (with an origin) are flagged once edited; origin rows stay untouched. */
    public void markModifiedSinceParent() {
        if (originId != null) modifiedSinceParent = true;
    }
}
