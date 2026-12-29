package com.familiemunshi.jpa.daos;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.*;

@Entity
@Table(name = "size_chart_templates")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SizeChartTemplateDao {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, length = 200)
    private String name;

    @Builder.Default
    @Column(nullable = false, length = 200)
    private String category = "";

    @Builder.Default
    @Column(nullable = false, length = 200)
    private String fit = "";

    @Builder.Default
    @Column(nullable = false, length = 50)
    private String division = "";

    @Column(name = "image_key", length = 500)
    private String imageKey;

    @Column(name = "additional_image_key", length = 500)
    private String additionalImageKey;

    @Builder.Default
    @Column(name = "gpr_description", nullable = false, length = 4000)
    private String gprDescription = "";

    @Builder.Default
    @Column(name = "gpr_history", nullable = false, length = 4000)
    private String gprHistory = "";

    @Column(name = "size_range_id", nullable = false)
    private UUID sizeRangeId;

    @Builder.Default
    @Column(nullable = false, length = 20)
    private String status = "Draft";

    @Builder.Default
    @Column(nullable = false, length = 10)
    private String unit = "CM";

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private Map<String, String> info = new LinkedHashMap<>();

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<SizeLibraryJson.MeasurementRow> rows = new ArrayList<>();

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
