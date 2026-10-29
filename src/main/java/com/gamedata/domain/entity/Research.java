package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "researches",
        uniqueConstraints = @UniqueConstraint(name = "uk_researches_version_code", columnNames = {"version_id", "code"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(callSuper = false, of = "id")
@ToString(of = {"name", "tier"})
public class Research extends VersionedEntity {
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

    @Column(length = 1000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "skill_id")
    private Skill skill;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "research_prerequisites", joinColumns = @JoinColumn(name = "research_id"), inverseJoinColumns = @JoinColumn(name = "prerequisite_id"))
    @Builder.Default
    private Set<Research> prerequisites = new HashSet<>();

    @ManyToMany(mappedBy = "prerequisites", fetch = FetchType.LAZY)
    @Builder.Default
    private Set<Research> unlockedBy = new HashSet<>();

    @OneToMany(mappedBy = "research")
    @Builder.Default
    private List<Item> unlockedItems = new ArrayList<>();

    public Research(String name, Integer tier) {
        this.name = name;
        this.tier = tier;
    }

    public void addPrerequisite(Research prerequisite) {
        this.prerequisites.add(prerequisite);
    }

    public void removePrerequisite(Research prerequisite) {
        this.prerequisites.remove(prerequisite);
    }

    public void addUnlockedItem(Item item) {
        unlockedItems.add(item);
        item.setResearch(this);
    }

    public void removeUnlockedItem(Item item) {
        unlockedItems.remove(item);
        item.setResearch(null);
    }

    public int getTotalUnlockedItems() {
        return unlockedItems.size();
    }

    public int getPrerequisiteCount() {
        return prerequisites.size();
    }
}
