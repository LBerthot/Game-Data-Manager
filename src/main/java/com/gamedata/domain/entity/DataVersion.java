package com.gamedata.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "data_versions",
        uniqueConstraints = @UniqueConstraint(name = "uk_version_package_code", columnNames = {"package_id", "version_code"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
@ToString(of = {"versionCode", "versionNumber"})
public class DataVersion {

    public static final String INITIAL_VERSION_CODE = "1.0";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "package_id", nullable = false)
    private DataPackage dataPackage;

    @Column(name = "version_code", nullable = false, length = 20)
    private String versionCode;

    @Column(nullable = false)
    private Integer versionNumber;

    @Column(length = 500)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_version_id")
    private DataVersion parentVersion;

    @Column(nullable = false)
    private boolean activated;

    @Column(nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
