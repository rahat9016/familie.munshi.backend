package com.familiemunshi.jpa.daos;

import com.familiemunshi.service.support.PlmListRow;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.*;

@Entity
@Table(name = "care_labels")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CareLabelDao implements PlmListRow {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, length = 20, updatable = false)
    private String code;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "care_type", nullable = false, length = 40)
    private String careType;

    @Column(nullable = false, length = 10)
    private String purpose;

    @Builder.Default
    @Column(nullable = false, length = 50)
    private String symbol = "";

    @Builder.Default
    @Column(nullable = false, length = 2000)
    private String german = "";

    @Builder.Default
    @Column(nullable = false, length = 2000)
    private String english = "";

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<String> languages = new ArrayList<>();

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private Map<String, String> translations = new LinkedHashMap<>();

    @Column(name = "image_key", length = 500)
    private String imageKey;

    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;

    @Builder.Default
    @Column(nullable = false)
    private int position = 0;

    @Builder.Default
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
