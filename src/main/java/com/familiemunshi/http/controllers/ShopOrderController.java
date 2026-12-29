package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.responses.PaginatedResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.CouponService;
import com.familiemunshi.service.CouponService.Applied;
import com.familiemunshi.service.CouponService.Coupon;
import com.familiemunshi.service.CouponService.CouponInput;
import com.familiemunshi.service.ShopOrderService;
import com.familiemunshi.service.ShopOrderService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

/** Retail web-shop orders (checkout, the customer's order history, the admin order desk) and coupons. */
@Tag(name = "Shop orders", description = "Web-shop checkout, customer orders, returns, admin order desk and coupons")
@Validated
@RestController
@RequestMapping(API_BASE)
@RequiredArgsConstructor
public class ShopOrderController {

    public record CustomerRequest(@NotBlank @Size(max = 120) String firstName, @NotBlank @Size(max = 120) String lastName,
                                  @NotBlank @Email @Size(max = 320) String email, @NotBlank @Size(max = 30) String phone) {
    }

    public record AddressRequest(@NotBlank @Size(max = 100) String country, @NotBlank @Size(max = 100) String city,
                                 @Size(max = 100) String region, @Size(max = 100) String area,
                                 @NotBlank @Size(max = 300) String addressLine1, @Size(max = 300) String addressLine2,
                                 @Size(max = 20) String zipCode, @Size(max = 200) String company) {
    }

    public record LineRequest(@NotBlank @Size(max = 200) String slug, @Size(max = 200) String color,
                              @Size(max = 40) String size, @Min(1) @Max(99) int qty) {
    }

    public record PlaceOrderRequest(@NotNull @Valid CustomerRequest customer, @NotNull @Valid AddressRequest shippingAddress,
                                    @NotBlank @Pattern(regexp = "COD|CARD|PAYPAL|KLARNA") String paymentMethod,
                                    @NotEmpty @Size(max = 50) List<@Valid LineRequest> items,
                                    @Size(max = 40) String couponCode, @Size(max = 1000) String note,
                                    @Size(max = 40) String teamwearOrderNumber) {
    }

    public record LookupRequest(@NotBlank @Size(max = 40) String number, @NotBlank @Email String email) {
    }

    public record CancelRequest(@Email String email, @Size(max = 500) String reason) {
    }

    public record ReturnLineRequest(@NotNull UUID itemId, @Min(1) int qty) {
    }

    public record ReturnRequest(@NotEmpty @Size(max = 50) List<@Valid ReturnLineRequest> items,
                                @NotBlank @Size(max = 1000) String reason) {
    }

    public record StatusRequest(@Pattern(regexp = "PLACED|CONFIRMED|PROCESSING|SHIPPED|DELIVERED|CANCELLED|RETURNED") String status,
                                @Size(max = 1000) String note, @Size(max = 100) String trackingNumber) {
    }

    public record PaymentRequest(@NotBlank @Pattern(regexp = "PENDING|PAID|FAILED|REFUNDED") String paymentStatus,
                                 @Size(max = 1000) String note) {
    }

    public record ReturnStatusRequest(@NotBlank @Pattern(regexp = "APPROVED|REJECTED|RECEIVED|REFUNDED") String status) {
    }

    public record CouponRequest(@NotBlank @Size(max = 40) @Pattern(regexp = "[A-Za-z0-9_-]+") String code,
                                @NotBlank @Pattern(regexp = "PERCENTAGE|FIXED") String discountType,
                                @NotNull @DecimalMin(value = "0.01") BigDecimal discountValue,
                                @DecimalMin("0") BigDecimal minOrderAmount, @DecimalMin("0") BigDecimal maxDiscount,
                                @Min(1) Integer usageLimit, LocalDate expiresAt, Boolean isActive) {
    }

    public record CouponUpdateRequest(@Size(min = 1, max = 40) @Pattern(regexp = "[A-Za-z0-9_-]+") String code,
                                      @Pattern(regexp = "PERCENTAGE|FIXED") String discountType,
                                      @DecimalMin(value = "0.01") BigDecimal discountValue,
                                      @DecimalMin("0") BigDecimal minOrderAmount, @DecimalMin("0") BigDecimal maxDiscount,
                                      @Min(0) Integer usageLimit, LocalDate expiresAt, Boolean isActive) {
    }

    public record ValidateCouponRequest(@NotBlank @Size(max = 40) String code, @NotNull @DecimalMin("0") BigDecimal subtotal) {
    }

    private final ShopOrderService orders;
    private final CouponService coupons;

    // ── checkout (guest or signed in) ───────────────────────────────────

    @PostMapping(value = PUBLIC_SHOP + SHOP_ORDERS, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Place an order; prices are taken from the launched styles. Cash on delivery only for now.")
    public ResponseEntity<SuccessResponse<Order>> place(Authentication auth, @Valid @RequestBody PlaceOrderRequest r) {
        PlaceInput in = new PlaceInput(
                new Customer(r.customer().firstName(), r.customer().lastName(), r.customer().email(), r.customer().phone()),
                new Address(r.shippingAddress().country(), r.shippingAddress().city(), r.shippingAddress().region(),
                        r.shippingAddress().area(), r.shippingAddress().addressLine1(), r.shippingAddress().addressLine2(),
                        r.shippingAddress().zipCode(), r.shippingAddress().company()),
                r.paymentMethod(),
                r.items().stream().map(l -> new LineInput(l.slug(), l.color(), l.size(), l.qty())).toList(),
                r.couponCode(), r.note(), r.teamwearOrderNumber());
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Order placed successfully", orders.place(in, userId(auth))));
    }

    @PostMapping(value = PUBLIC_SHOP + SHOP_ORDERS + "/lookup", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Guest order tracking: order number + the e-mail it was placed with.")
    public ResponseEntity<SuccessResponse<Order>> lookup(@Valid @RequestBody LookupRequest r) {
        return ResponseEntity.ok(SuccessResponse.of("Order retrieved successfully", orders.lookup(r.number(), r.email())));
    }

    @PostMapping(value = PUBLIC_SHOP + SHOP_ORDERS + "/{number}/cancel", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Guest cancel (needs the order e-mail) while the order is PLACED or CONFIRMED.")
    public ResponseEntity<SuccessResponse<Order>> guestCancel(@PathVariable String number, @Valid @RequestBody CancelRequest r) {
        return ResponseEntity.ok(SuccessResponse.of("Order cancelled successfully",
                orders.cancelByCustomer(number, null, r.email(), r.reason())));
    }

    @PostMapping(value = PUBLIC_SHOP + COUPONS + "/validate", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Check a coupon code against a cart subtotal (does not use it up).")
    public ResponseEntity<SuccessResponse<Applied>> validateCoupon(@Valid @RequestBody ValidateCouponRequest r) {
        return ResponseEntity.ok(SuccessResponse.of("Coupon applied", coupons.quote(r.code(), r.subtotal())));
    }

    // ── my orders ───────────────────────────────────────────────────────

    @GetMapping(SHOP_ORDERS + "/mine")
    @Operation(summary = "My orders, newest first, with items, history and returns.")
    public ResponseEntity<SuccessResponse<List<Order>>> mine(Authentication auth) {
        return ResponseEntity.ok(SuccessResponse.of("Orders retrieved successfully", orders.mine(user(auth))));
    }

    @GetMapping(SHOP_ORDERS + "/mine/{number}")
    @Operation(summary = "One of my orders.")
    public ResponseEntity<SuccessResponse<Order>> mineOne(Authentication auth, @PathVariable String number) {
        return ResponseEntity.ok(SuccessResponse.of("Order retrieved successfully", orders.mine(user(auth), number)));
    }

    @PostMapping(value = SHOP_ORDERS + "/mine/{number}/cancel", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Cancel my order while it is PLACED or CONFIRMED.")
    public ResponseEntity<SuccessResponse<Order>> cancelMine(Authentication auth, @PathVariable String number,
                                                             @Valid @RequestBody CancelRequest r) {
        return ResponseEntity.ok(SuccessResponse.of("Order cancelled successfully",
                orders.cancelByCustomer(number, user(auth), null, r.reason())));
    }

    @PostMapping(value = SHOP_ORDERS + "/mine/{number}/returns", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Request a return of delivered items (within 14 days of delivery).")
    public ResponseEntity<SuccessResponse<Order>> requestReturn(Authentication auth, @PathVariable String number,
                                                                @Valid @RequestBody ReturnRequest r) {
        List<ReturnLine> lines = r.items().stream().map(l -> new ReturnLine(l.itemId(), l.qty())).toList();
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Return requested successfully",
                orders.requestReturn(number, user(auth), lines, r.reason())));
    }

    // ── admin order desk ────────────────────────────────────────────────

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'ORDER_READ')")
    @GetMapping(SHOP_ORDERS)
    @Operation(summary = "All orders, newest first; search by number, customer, e-mail or phone.")
    public ResponseEntity<PaginatedResponse<Order>> list(@RequestParam(defaultValue = "1") @Min(1) int page,
                                                         @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit,
                                                         @RequestParam(required = false) String search,
                                                         @RequestParam(required = false) String status,
                                                         @RequestParam(required = false) String paymentStatus) {
        Page<Order> result = orders.page(page, limit, search, status, paymentStatus);
        return ResponseEntity.ok(PaginatedResponse.of("Orders retrieved successfully", result, result.getContent()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'ORDER_READ')")
    @GetMapping(SHOP_ORDERS + "/{number}")
    @Operation(summary = "One order with items, history and returns.")
    public ResponseEntity<SuccessResponse<Order>> get(@PathVariable String number) {
        return ResponseEntity.ok(SuccessResponse.of("Order retrieved successfully", orders.get(number)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'ORDER_UPDATE')")
    @PatchMapping(value = SHOP_ORDERS + "/{number}/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Move the order forward, set the tracking number or add a note.")
    public ResponseEntity<SuccessResponse<Order>> status(Authentication auth, @PathVariable String number,
                                                         @Valid @RequestBody StatusRequest r) {
        return ResponseEntity.ok(SuccessResponse.of("Order updated successfully",
                orders.updateStatus(number, r.status(), r.note(), r.trackingNumber(), user(auth))));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'ORDER_UPDATE')")
    @PatchMapping(value = SHOP_ORDERS + "/{number}/payment", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Record the payment status (e.g. cash received on delivery).")
    public ResponseEntity<SuccessResponse<Order>> payment(Authentication auth, @PathVariable String number,
                                                          @Valid @RequestBody PaymentRequest r) {
        return ResponseEntity.ok(SuccessResponse.of("Payment updated successfully",
                orders.updatePayment(number, r.paymentStatus(), r.note(), user(auth))));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'ORDER_READ')")
    @GetMapping(SHOP_ORDER_RETURNS)
    @Operation(summary = "Return requests across all orders, newest first.")
    public ResponseEntity<SuccessResponse<List<Map<String, Object>>>> returns(@RequestParam(required = false) String status) {
        return ResponseEntity.ok(SuccessResponse.of("Returns retrieved successfully", orders.returns(status)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'ORDER_UPDATE')")
    @PatchMapping(value = SHOP_ORDER_RETURNS + ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Approve, reject, receive or refund a return request.")
    public ResponseEntity<SuccessResponse<Order>> updateReturn(Authentication auth, @PathVariable UUID id,
                                                               @Valid @RequestBody ReturnStatusRequest r) {
        return ResponseEntity.ok(SuccessResponse.of("Return updated successfully", orders.updateReturn(id, r.status(), user(auth))));
    }

    // ── coupons ─────────────────────────────────────────────────────────

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'COUPON_VIEW')")
    @GetMapping(COUPONS)
    @Operation(summary = "All coupons, newest first.")
    public ResponseEntity<SuccessResponse<List<Coupon>>> coupons() {
        return ResponseEntity.ok(SuccessResponse.of("Coupons retrieved successfully", coupons.list()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'COUPON_CREATE')")
    @PostMapping(value = COUPONS, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create a coupon; codes are case-insensitive and unique.")
    public ResponseEntity<SuccessResponse<Coupon>> createCoupon(@Valid @RequestBody CouponRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Coupon created successfully",
                coupons.create(new CouponInput(r.code(), r.discountType(), r.discountValue(), r.minOrderAmount(),
                        r.maxDiscount(), r.usageLimit(), r.expiresAt(), r.isActive()))));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'COUPON_UPDATE')")
    @PatchMapping(value = COUPONS + ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update of a coupon.")
    public ResponseEntity<SuccessResponse<Coupon>> updateCoupon(@PathVariable UUID id, @Valid @RequestBody CouponUpdateRequest r) {
        return ResponseEntity.ok(SuccessResponse.of("Coupon updated successfully",
                coupons.update(id, new CouponInput(r.code(), r.discountType(), r.discountValue(), r.minOrderAmount(),
                        r.maxDiscount(), r.usageLimit(), r.expiresAt(), r.isActive()))));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'COUPON_DELETE')")
    @DeleteMapping(COUPONS + ID)
    @Operation(summary = "Delete a coupon (orders keep the code they used).")
    public ResponseEntity<SuccessResponse<Void>> deleteCoupon(@PathVariable UUID id) {
        coupons.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("Coupon deleted successfully", null));
    }

    private static UUID user(Authentication auth) {
        return UUID.fromString(auth.getName());
    }

    private static UUID userId(Authentication auth) {
        if (auth == null || auth instanceof AnonymousAuthenticationToken) return null;
        try {
            return UUID.fromString(auth.getName());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
