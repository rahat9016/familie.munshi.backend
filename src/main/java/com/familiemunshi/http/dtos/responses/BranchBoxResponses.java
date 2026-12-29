package com.familiemunshi.http.dtos.responses;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BranchBoxResponses {

    private BranchBoxResponses() {
    }

    public record BoxItemResponse(String articleId, String colorway, String size, int qty) {
    }

    public record BoxResponse(UUID id, UUID branchId, String code, String name, String note,
                              List<BoxItemResponse> items, Instant createdAt, String createdBy) {
    }

    public record StockMoveResponse(UUID id, UUID boxId, String boxCode, UUID branchId, String articleId, String colorway,
                                    String size, int qty, String reason, String reference, Instant at, String by) {
    }

    /** Pieces of one style in every box, keyed "style|colorway|size", plus the total. */
    public record StyleStockResponse(String articleId, Map<String, Integer> bySku, long total) {
    }

    public record DeliveryResponse(int taken, int shortQty) {
    }

    /** Pieces taken, pieces no box held, and lines that are not a style SKU. */
    public record OrderDeliveryResponse(int taken, int shortQty, int unmatched) {
    }
}
