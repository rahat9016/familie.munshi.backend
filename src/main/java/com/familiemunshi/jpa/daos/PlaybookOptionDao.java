package com.familiemunshi.jpa.daos;

import com.familiemunshi.service.support.PlmListRow;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Entity
@Table(name = "playbook_options")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlaybookOptionDao implements PlmListRow {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 100)
    private String type;

    @Column(name = "application_area", nullable = false, length = 40)
    private String applicationArea;

    @Builder.Default
    @Column(nullable = false, length = 2000)
    private String description = "";

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "image_keys", nullable = false, columnDefinition = "jsonb")
    private List<String> imageKeys = new ArrayList<>();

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
