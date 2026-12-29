package com.familiemunshi.jpa.daos;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "branch_boxes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BranchBoxDao {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "branch_id", nullable = false, updatable = false)
    private UUID branchId;

    @Column(nullable = false, length = 40)
    private String code;

    @Builder.Default
    @Column(nullable = false, length = 200)
    private String name = "";

    @Builder.Default
    @Column(nullable = false, length = 2000)
    private String note = "";

    @Builder.Default
    @Column(name = "created_by", nullable = false, length = 200)
    private String createdBy = "";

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
