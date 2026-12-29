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
@Table(name = "materials")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MaterialDao implements PlmListRow {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, length = 40, updatable = false)
    private String code;

    @Column(nullable = false, length = 300)
    private String material;

    @Column(name = "material_type", nullable = false, length = 50)
    private String materialType;

    @Builder.Default
    @Column(name = "material_class", nullable = false, length = 200)
    private String materialClass = "";

    @Builder.Default
    @Column(name = "material_sub_class", nullable = false, length = 200)
    private String materialSubClass = "";

    @Builder.Default
    @Column(name = "approval_state", nullable = false, length = 10)
    private String approvalState = "Draft";

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "is_sustainable", nullable = false)
    private boolean sustainable;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> details = new LinkedHashMap<>();

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "image_keys", nullable = false, columnDefinition = "jsonb")
    private List<String> imageKeys = new ArrayList<>();

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "colored_materials", nullable = false, columnDefinition = "jsonb")
    private List<Map<String, Object>> coloredMaterials = new ArrayList<>();

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "material_sizes", nullable = false, columnDefinition = "jsonb")
    private List<Map<String, Object>> materialSizes = new ArrayList<>();

    @Builder.Default
    @Column(name = "created_by", nullable = false, length = 200)
    private String createdBy = "";

    @Builder.Default
    @Column(name = "modified_by", nullable = false, length = 200)
    private String modifiedBy = "";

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
