package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "resource_types")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
@ToString(of = "name")
public class ResourceType {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(length = 500)
    private String description;

    @Column
    private Double durability;

    @Column
    private Double weight;

    @Column
    private Double inflammability;

    @Column
    private Double decayRate;

    @OneToMany(mappedBy = "resourceType", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Material> materials = new ArrayList<>();

    public ResourceType(String name) {
        this.name = name;
    }

    public void addMaterial(Material material) {
        materials.add(material);
        material.setResourceType(this);
    }

    public void removeMaterial(Material material) {
        materials.remove(material);
        material.setResourceType(null);
    }
}
