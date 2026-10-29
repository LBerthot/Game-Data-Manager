package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "skills",
        uniqueConstraints = @UniqueConstraint(name = "uk_skills_version_code", columnNames = {"version_id", "code"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(callSuper = false, of = "id")
@ToString(of = "name")
public class Skill extends VersionedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(length = 500)
    private String description;
    
    @Column(length = 7)
    @Builder.Default
    private String color = "#3498db";

    @Column(length = 20)
    @Enumerated(EnumType.STRING)
    private SkillCategory category;

    @OneToMany(mappedBy = "skill", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private Set<SkillCharacteristicLink> characteristicLinks = new HashSet<>();

    @OneToMany(mappedBy = "skill", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private Set<Ability> abilities = new HashSet<>();

    @OneToMany(mappedBy = "skill", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private Set<SkillAction> actions = new HashSet<>();

    public Skill(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public Skill(String code, String name, String description) {
        this.code = code;
        this.name = name;
        this.description = description;
    }
}
