package com.familiemunshi.jpa.daos;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "stock_moves")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockMoveDao {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    /** NULL once the (empty) box was deleted; the move stays in the ledger (V38). */
    @Column(name = "box_id", updatable = false)
    private UUID boxId;

    /** Box code when the move was booked, so history still names a deleted box. */
    @Builder.Default
    @Column(name = "box_code", nullable = false, length = 40, updatable = false)
    private String boxCode = "";

    @Column(name = "branch_id", nullable = false, updatable = false)
    private UUID branchId;

    @Column(name = "style_number", nullable = false, length = 20, updatable = false)
    private String styleNumber;

    @Column(nullable = false, length = 60, updatable = false)
    private String colorway;

    @Column(nullable = false, length = 40, updatable = false)
    private String size;

    /** Signed: positive went in, negative went out. */
    @Column(nullable = false, updatable = false)
    private int qty;

    @Column(nullable = false, length = 20, updatable = false)
    private String reason;

    @Builder.Default
    @Column(nullable = false, length = 200, updatable = false)
    private String reference = "";

    @Builder.Default
    @Column(name = "moved_by", nullable = false, length = 200, updatable = false)
    private String movedBy = "";

    @Builder.Default
    @Column(name = "moved_at", nullable = false, updatable = false)
    private Instant movedAt = Instant.now();
}
