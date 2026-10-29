package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "items",
        uniqueConstraints = @UniqueConstraint(name = "uk_items_version_code", columnNames = {"version_id", "code"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(callSuper = false, of = "id")
@ToString(of = {"name", "type", "tier"})
public class Item extends VersionedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    @Builder.Default
    private Integer tier = 1;

    @Column(length = 1000)
    private String description;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "item_materials", joinColumns = @JoinColumn(name = "item_id"), inverseJoinColumns = @JoinColumn(name = "material_id"))
    @Builder.Default
    private Set<Material> materials = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "item_resource_types", joinColumns = @JoinColumn(name = "item_id"), inverseJoinColumns = @JoinColumn(name = "resource_type_id"))
    @Builder.Default
    private Set<ResourceType> resourceTypes = new HashSet<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "research_id")
    private Research research;

    public Item(String name, String type, Integer tier) {
        this.name = name;
        this.type = type;
        this.tier = tier;
    }

    public void addMaterial(Material material) {
        this.materials.add(material);
        material.getItems().add(this);
    }

    public void removeMaterial(Material material) {
        this.materials.remove(material);
        material.getItems().remove(this);
    }

    public void addResourceType(ResourceType resourceType) {
        this.resourceTypes.add(resourceType);
    }

    public void removeResourceType(ResourceType resourceType) {
        this.resourceTypes.remove(resourceType);
    }
}
