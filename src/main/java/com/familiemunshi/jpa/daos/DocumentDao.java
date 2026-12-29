package com.familiemunshi.jpa.daos;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "documents")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentDao {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, length = 20, updatable = false)
    private String section;

    @Column(nullable = false, length = 300)
    private String name;

    @Builder.Default
    @Column(nullable = false, length = 4000)
    private String description = "";

    @Column(name = "document_type", nullable = false, length = 60)
    private String documentType;

    @Builder.Default
    @Column(name = "person_name", nullable = false, length = 200)
    private String personName = "";

    @Builder.Default
    @Column(name = "certificate_no", nullable = false, length = 60)
    private String certificateNo = "";

    /** {name, type, size} of the uploaded file; null when none. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> file;

    @Builder.Default
    @Column(name = "image_key", nullable = false, length = 500)
    private String imageKey = "";

    @Builder.Default
    @Column(nullable = false)
    private int position = 0;

    @Builder.Default
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
