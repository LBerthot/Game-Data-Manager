package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "skill_actions",
        uniqueConstraints = @UniqueConstraint(name = "uk_skill_actions_version_code", columnNames = {"version_id", "code"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(callSuper = false, of = "id")
@ToString(of = {"name", "baseXp"})
public class SkillAction extends VersionedEntity {

    /** Multiplicative XP factor applied per tier (1.1 = +10% per tier). */
    public static final double DEFAULT_TIER_MODIFIER = 1.1;
    public static final double MIN_TIER_MODIFIER = 1.0;
    public static final double MAX_TIER_MODIFIER = 10.0;
    public static final double DEFAULT_BASE_XP = 10.0;
    public static final int DEFAULT_USAGE_FREQUENCY = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Column(nullable = false)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    @Builder.Default
    private Double baseXp = DEFAULT_BASE_XP;

    @Column(nullable = false)
    @Builder.Default
    private Double tierModifier = DEFAULT_TIER_MODIFIER;

    /**
     * Usage frequency: 1 = very rare, 2 = rare, 3 = moderate, 4 = frequent, 5 = very frequent.
     * Represents how often a player is expected to perform this action.
     */
    @Column(nullable = false)
    @Builder.Default
    private Integer usageFrequency = DEFAULT_USAGE_FREQUENCY;

    @OneToMany(mappedBy = "skillAction", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ActionCharacteristicDistribution> distributions = new ArrayList<>();
}
