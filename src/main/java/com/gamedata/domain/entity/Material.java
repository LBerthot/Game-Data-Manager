package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "materials",
        uniqueConstraints = @UniqueConstraint(name = "uk_materials_version_code", columnNames = {"version_id", "code"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(callSuper = false, of = "id")
@ToString(of = {"name", "tier"})
public class Material extends VersionedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    @Builder.Default
    private Integer tier = 1;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resource_type_id")
    private ResourceType resourceType;

    @ManyToMany(mappedBy = "materials")
    @Builder.Default
    private Set<Item> items = new HashSet<>();

    public Material(String name, Integer tier) {
        this.name = name;
        this.tier = tier;
    }
}
