package com.familiemunshi.jpa.daos;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/** One workspace section (samples, BOMs, SKUs, ...) of a style, saved whole. */
@Entity
@Table(name = "style_sections")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StyleSectionDao {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "style_id", nullable = false, updatable = false)
    private UUID styleId;

    @Column(nullable = false, length = 40, updatable = false)
    private String section;

    /** A JSON array or object (stored image keys as `plm-image:` markers). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private Object data;

    @Builder.Default
    @Column(nullable = false)
    private int version = 0;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID();
        updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
