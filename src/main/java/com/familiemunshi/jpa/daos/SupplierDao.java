package com.familiemunshi.jpa.daos;

import com.familiemunshi.service.enums.SupplierState;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "suppliers",
        indexes = {
                @Index(name = "idx_suppliers_position", columnList = "position"),
                @Index(name = "idx_suppliers_state", columnList = "state")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupplierDao {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, length = 20, unique = true, updatable = false)
    private String code;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 255)
    private String email;

    @Column(name = "contact_number", length = 50)
    private String contactNumber;

    @Column(length = 1000)
    private String address;

    @Column(length = 1000)
    private String address1;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SupplierState state = SupplierState.PENDING;

    @Column(length = 100)
    private String country;

    @Column(name = "port_of_origin", length = 200)
    private String portOfOrigin;

    @Column(name = "type_of_product", length = 500)
    private String typeOfProduct;

    @Column(name = "business_partner_type", length = 50)
    private String businessPartnerType;

    @Builder.Default
    @Column(name = "has_plm_access", nullable = false)
    private boolean hasPlmAccess = false;

    @Builder.Default
    @Column(name = "is_agent", nullable = false)
    private boolean agent = false;

    @Builder.Default
    @Column(name = "is_supplier", nullable = false)
    private boolean supplier = true;

    @Builder.Default
    @Column(nullable = false)
    private boolean compliant = false;

    @Column(length = 200)
    private String branch;

    /** ISO-4217 code ("USD"), V44. */
    @Column(length = 3)
    private String currency;

    @Builder.Default
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal commission = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "min_order_quantity", nullable = false)
    private int minOrderQuantity = 0;

    @Builder.Default
    @Column(name = "min_order_surcharge", nullable = false, precision = 12, scale = 2)
    private BigDecimal minOrderSurcharge = BigDecimal.ZERO;

    @Column(name = "payment_terms", length = 100)
    private String paymentTerms;

    @Builder.Default
    @Column(name = "volume_capacity", nullable = false)
    private int volumeCapacity = 0;

    @Column(name = "lead_time", length = 100)
    private String leadTime;

    @Builder.Default
    @Column(name = "initial_moq", nullable = false)
    private int initialMoq = 0;

    @Builder.Default
    @Column(name = "reorder_moq", nullable = false)
    private int reorderMoq = 0;

    @Builder.Default
    @Column(nullable = false)
    private int position = 0;

    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(name = "created_by_name", length = 200, updatable = false)
    private String createdByName;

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
