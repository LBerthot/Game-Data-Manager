package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "version_dependencies",
        uniqueConstraints = @UniqueConstraint(name = "uk_dependency_version_dep", columnNames = {"version_id", "depends_on_version_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class VersionDependency {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    private DataVersion version;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "depends_on_version_id", nullable = false)
    private DataVersion dependsOnVersion;

    /** Position in the declared dependency order — 0 is the highest priority, lower layers win less. */
    @Column
    private Integer priority;

    @Column(length = 500)
    private String reason;
}
