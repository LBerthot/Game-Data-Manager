package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "app_context")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AppContext {

    @Id
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "active_version_id", nullable = false)
    private DataVersion activeVersion;
}
