package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "skill_characteristic_links",
        uniqueConstraints = @UniqueConstraint(columnNames = {"skill_id", "characteristic_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(callSuper = false, of = {"skill", "characteristic"})
@ToString(of = {"id", "weight"})
public class SkillCharacteristicLink extends VersionedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "characteristic_id", nullable = false)
    private Characteristic characteristic;

    @Column(nullable = false)
    private Double weight;
}
