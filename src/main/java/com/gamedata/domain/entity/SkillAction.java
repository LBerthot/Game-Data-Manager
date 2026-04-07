package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "skill_actions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
@ToString(of = {"name", "baseXp"})
public class SkillAction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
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
    private Double baseXp = 10.0;

    @Column(nullable = false)
    @Builder.Default
    private Double tierModifier = 0.10;

    /**
     * Usage frequency: 1 = very rare, 2 = rare, 3 = moderate, 4 = frequent, 5 = very frequent.
     * Represents how often a player is expected to perform this action.
     */
    @Column(columnDefinition = "INTEGER DEFAULT 3")
    @Builder.Default
    private Integer usageFrequency = 3;

    @OneToMany(mappedBy = "skillAction", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ActionCharacteristicDistribution> distributions = new ArrayList<>();
}
