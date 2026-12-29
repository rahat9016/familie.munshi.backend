package com.familiemunshi.jpa.daos;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "styles")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StyleDao {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "style_number", nullable = false, unique = true, length = 20, updatable = false)
    private String styleNumber;

    @Builder.Default
    @Column(name = "style_type", nullable = false, length = 40)
    private String styleType = "";

    @Builder.Default
    @Column(name = "size_chart_template", nullable = false, length = 200)
    private String sizeChartTemplate = "";

    @Builder.Default
    @Column(name = "delivery_month", nullable = false, length = 20)
    private String deliveryMonth = "";

    @Builder.Default
    @Column(name = "collection_type", nullable = false, length = 60)
    private String collectionType = "";

    @Builder.Default
    @Column(name = "season_id", nullable = false, length = 80)
    private String seasonId = "";

    @Builder.Default
    @Column(name = "department_id", nullable = false, length = 80)
    private String departmentId = "";

    @Builder.Default
    @Column(name = "category_id", nullable = false, length = 80)
    private String categoryId = "";

    @Builder.Default
    @Column(name = "category_name", nullable = false, length = 200)
    private String categoryName = "";

    @Builder.Default
    @Column(name = "supplier_id", nullable = false, length = 200)
    private String supplierId = "";

    @Builder.Default
    @Column(name = "assigned_branch_id", nullable = false, length = 80)
    private String assignedBranchId = "";

    @Builder.Default
    @Column(name = "assigned_branch_name", nullable = false, length = 200)
    private String assignedBranchName = "";

    @Builder.Default
    @Column(name = "carry_over", nullable = false)
    private boolean carryOver = false;

    @Builder.Default
    @Column(name = "auto_proto_sr", nullable = false)
    private boolean autoProtoSr = false;

    @Builder.Default
    @Column(name = "auto_sms_sr", nullable = false)
    private boolean autoSmsSr = false;

    @Builder.Default
    @Column(name = "auto_ffp_sr", nullable = false)
    private boolean autoFfpSr = false;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<Map<String, Object>> classification = new ArrayList<>();

    @Builder.Default
    @Column(name = "copied_from", nullable = false, length = 20)
    private String copiedFrom = "";

    @Builder.Default
    @Column(name = "promote_status", nullable = false, length = 60)
    private String promoteStatus = "Concept";

    /** Properties page values (stored image keys as `plm-image:` markers). */
    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> properties = new LinkedHashMap<>();

    @Column(name = "created_by")
    private UUID createdBy;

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
        updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
