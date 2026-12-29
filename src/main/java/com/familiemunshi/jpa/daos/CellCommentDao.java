package com.familiemunshi.jpa.daos;

import com.familiemunshi.service.enums.CellCommentOwnerType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "cell_comments",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_cell_comments_cell",
                columnNames = {"owner_type", "owner_id", "row_key", "column_key"})
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CellCommentDao {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_type", nullable = false, length = 50)
    private CellCommentOwnerType ownerType;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Builder.Default
    @Column(name = "row_key", nullable = false, length = 100)
    private String rowKey = "";

    @Column(name = "column_key", nullable = false, length = 100)
    private String columnKey;

    @Column(nullable = false, columnDefinition = "text")
    private String html;

    @Builder.Default
    @Column(nullable = false, length = 7)
    private String color = "";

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
