package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "skills")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
@ToString(of = "name")
public class Skill {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(length = 500)
    private String description;
    
    @Column(length = 7)
    @Builder.Default
    private String color = "#3498db";

    public Skill(String name) {
        this.name = name;
    }

    public Skill(String name, String description) {
        this.name = name;
        this.description = description;
    }
}
