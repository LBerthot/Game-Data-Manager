package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "characteristics",
        uniqueConstraints = @UniqueConstraint(name = "uk_characteristics_version_code", columnNames = {"version_id", "code"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(callSuper = false, of = "id")
@ToString(of = {"code", "name"})
public class Characteristic extends VersionedEntity {

    public static final int CODE_MIN_LENGTH = 2;
    public static final int CODE_MAX_LENGTH = 4;
    public static final String CODE_PATTERN = "[A-Za-z]+";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = CODE_MAX_LENGTH)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(length = 7)
    @Builder.Default
    private String color = "#e74c3c";

    @OneToMany(mappedBy = "characteristic", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<SkillCharacteristicLink> linkedSkills = new ArrayList<>();

    public Characteristic(String code, String name) {
        this.code = code;
        this.name = name;
    }
}
