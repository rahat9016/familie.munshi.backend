package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.UUID;

public final class BranchBoxRequests {

    private BranchBoxRequests() {
    }

    @Schema(name = "BranchBoxRequest", description = "Create (branchId + code required) or partial update (null keeps).")
    public record BoxRequest(UUID branchId, @Size(min = 1, max = 40) String code, @Size(max = 200) String name,
                             @Size(max = 2000) String note) {
    }

    @Schema(name = "StockMoveRequest", description = "qty is positive; the reason decides in (PUT_IN, RETURN) or out.")
    public record StockMoveRequest(@NotNull UUID boxId, @NotBlank @Size(max = 20) String articleId,
                                   @NotBlank @Size(max = 60) String colorway, @NotBlank @Size(max = 40) String size,
                                   @NotNull @Min(1) @Max(1_000_000) Integer qty,
                                   @NotNull @Pattern(regexp = "PUT_IN|RETURN|DELIVERY|TAKE_OUT") String reason,
                                   @Size(max = 200) String reference) {
    }

    @Schema(name = "DeliveryRequest", description = "Take pieces of one SKU out of whichever boxes hold them.")
    public record DeliveryRequest(@NotBlank @Size(max = 20) String articleId, @NotBlank @Size(max = 60) String colorway,
                                  @NotBlank @Size(max = 40) String size, @NotNull @Min(1) @Max(1_000_000) Integer qty,
                                  @Size(max = 200) String reference) {
    }

    @Schema(name = "OrderDeliveryRequest", description = "Delivered order: each line's code is a Variant # Production, "
            + "Variant # Sample or Style SKU; matching pieces leave the boxes.")
    public record OrderDeliveryRequest(@Size(max = 200) String reference,
                                       @NotNull @Size(min = 1, max = 500) java.util.List<@Valid @NotNull OrderLine> lines) {
    }

    public record OrderLine(@NotBlank @Size(max = 200) String code, @NotNull @Min(1) @Max(1_000_000) Integer qty) {
    }
}
