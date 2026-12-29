package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.CustomerListService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

/** The signed-in customer's own bag, wishlist and trial room. */
@Tag(name = "Customer lists", description = "Bag, wishlist and trial room of the signed-in customer")
@RestController
@RequestMapping(API_BASE + CUSTOMER_LISTS)
@RequiredArgsConstructor
public class CustomerListController {

    public record ListRequest(@NotNull List<Object> items) {
    }

    private final CustomerListService lists;

    @GetMapping("/{kind}")
    @Operation(summary = "kind = cart | wishlist | trial-room.")
    public ResponseEntity<SuccessResponse<List<Object>>> get(Authentication auth, @PathVariable String kind) {
        return ResponseEntity.ok(SuccessResponse.of("List retrieved successfully", lists.get(user(auth), kind)));
    }

    @PutMapping(value = "/{kind}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Replace the whole list (cart: line objects; wishlist / trial-room: product slugs).")
    public ResponseEntity<SuccessResponse<List<Object>>> put(Authentication auth, @PathVariable String kind,
                                                             @Valid @RequestBody ListRequest r) {
        return ResponseEntity.ok(SuccessResponse.of("List saved successfully", lists.put(user(auth), kind, r.items())));
    }

    private static UUID user(Authentication auth) {
        return UUID.fromString(auth.getName());
    }
}
