package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "abilities",
        uniqueConstraints = @UniqueConstraint(name = "uk_abilities_version_code", columnNames = {"version_id", "code"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(callSuper = false, of = "id")
@ToString(of = {"name", "unlockLevel"})
public class Ability extends VersionedEntity {

    public static final int MAX_PER_SKILL = 10;
    public static final int MIN_UNLOCK_LEVEL = 10;
    public static final int MAX_UNLOCK_LEVEL = 100;
    public static final int UNLOCK_LEVEL_STEP = 10;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "skill_id")
    private Skill skill;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "characteristic_id")
    private Characteristic characteristic;

    @Column(nullable = false)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "unlock_level", nullable = false)
    private Integer unlockLevel;

    @Column(length = 500)
    private String effectDescription;
}
