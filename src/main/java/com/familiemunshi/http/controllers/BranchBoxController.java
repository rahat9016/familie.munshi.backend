package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.BranchBoxRequests.*;
import com.familiemunshi.http.dtos.responses.BranchBoxResponses.*;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.BranchBoxService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Branch boxes", description = "Storage boxes of a branch, their stock and stock moves")
@RestController
@RequestMapping(API_BASE)
@RequiredArgsConstructor
public class BranchBoxController {

    private final BranchBoxService service;

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'BOX_VIEW')")
    @GetMapping(BRANCH_BOXES)
    @Operation(summary = "Boxes of a branch with their pieces.")
    public ResponseEntity<SuccessResponse<List<BoxResponse>>> list(@RequestParam UUID branchId) {
        return ResponseEntity.ok(SuccessResponse.of("Boxes retrieved successfully", service.list(branchId)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'BOX_CREATE')")
    @PostMapping(value = BRANCH_BOXES, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create a box (code unique per branch).")
    public ResponseEntity<SuccessResponse<BoxResponse>> create(Authentication auth, @Valid @RequestBody BoxRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Box created successfully",
                service.create(request, UUID.fromString(auth.getName()))));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'BOX_UPDATE')")
    @PatchMapping(value = BRANCH_BOXES + "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Rename / re-code / note.")
    public ResponseEntity<SuccessResponse<BoxResponse>> update(@PathVariable UUID id, @Valid @RequestBody BoxRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Box updated successfully", service.update(id, request)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'BOX_DELETE')")
    @DeleteMapping(BRANCH_BOXES + "/{id}")
    @Operation(summary = "Delete an empty box (409 while it holds pieces).")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("Box deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'BOX_VIEW')")
    @GetMapping(BRANCH_BOXES + "/{id}/moves")
    @Operation(summary = "Stock ledger of a box, oldest first.")
    public ResponseEntity<SuccessResponse<List<StockMoveResponse>>> moves(@PathVariable UUID id) {
        return ResponseEntity.ok(SuccessResponse.of("Stock moves retrieved successfully", service.moves(id)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'BOX_UPDATE')")
    @PostMapping(value = STOCK_MOVES, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Put pieces in or take them out of a box (409 when not enough).")
    public ResponseEntity<SuccessResponse<BoxResponse>> move(Authentication auth, @Valid @RequestBody StockMoveRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Stock moved successfully",
                service.move(request, UUID.fromString(auth.getName()))));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'BOX_UPDATE')")
    @PostMapping(value = STOCK_MOVES + "/deliver", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Order delivered: take a SKU's pieces from the boxes holding it, fullest first.")
    public ResponseEntity<SuccessResponse<DeliveryResponse>> deliver(Authentication auth,
                                                                     @Valid @RequestBody DeliveryRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Delivery taken from stock",
                service.deliver(request, UUID.fromString(auth.getName()))));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'BOX_UPDATE')")
    @PostMapping(value = STOCK_MOVES + "/deliver-order", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Order delivered: resolve each line's SKU code and take its pieces out of the boxes.")
    public ResponseEntity<SuccessResponse<OrderDeliveryResponse>> deliverOrder(Authentication auth,
                                                                               @Valid @RequestBody OrderDeliveryRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Order delivery taken from stock",
                service.deliverOrder(request, UUID.fromString(auth.getName()))));
    }

    @PreAuthorize("@permissionAuthorizationService.hasAnyPermission(authentication, 'BOX_VIEW', 'STYLE_VIEW')")
    @GetMapping(STYLE_STOCK)
    @Operation(summary = "Pieces of one style in every box, by SKU.")
    public ResponseEntity<SuccessResponse<StyleStockResponse>> stockOf(@RequestParam String style) {
        return ResponseEntity.ok(SuccessResponse.of("Stock retrieved successfully", service.stockOf(style)));
    }
}
