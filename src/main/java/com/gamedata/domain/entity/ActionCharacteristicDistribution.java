package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "action_characteristic_distributions",
        uniqueConstraints = @UniqueConstraint(columnNames = {"skill_action_id", "characteristic_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "percentage"})
public class ActionCharacteristicDistribution {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "skill_action_id", nullable = false)
    private SkillAction skillAction;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "characteristic_id", nullable = false)
    private Characteristic characteristic;

    @Column(nullable = false)
    private Double percentage;
}
