package com.familiemunshi.jpa.daos;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;

@Entity
@Table(name = "published_styles")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublishedStyleDao {

    @Id
    @Column(name = "style_number", nullable = false, updatable = false, length = 20)
    private String styleNumber;

    /** IPublishedStyle (stored image keys as `plm-image:` markers). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> data;

    @Builder.Default
    @Column(name = "published_at", nullable = false, updatable = false)
    private Instant publishedAt = Instant.now();

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
