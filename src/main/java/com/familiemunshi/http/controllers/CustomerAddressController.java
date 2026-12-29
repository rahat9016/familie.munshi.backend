package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.CustomerAddressService;
import com.familiemunshi.service.CustomerAddressService.Address;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

/** The signed-in customer's own address book (no admin access to others). */
@Tag(name = "Addresses", description = "Customer address book")
@RestController
@RequestMapping(API_BASE + ADDRESSES)
@RequiredArgsConstructor
public class CustomerAddressController {

    private static final String TYPES = "HOME|OFFICE|SHIPPING|BILLING";

    public record CreateAddressRequest(
            @Pattern(regexp = TYPES) String addressType,
            @NotBlank @Size(max = 120) String firstName,
            @NotBlank @Size(max = 120) String lastName,
            @NotBlank @Size(max = 30) String phone,
            @Email @Size(max = 320) String email,
            @Size(max = 200) String company,
            @NotBlank @Size(max = 100) String country,
            @NotBlank @Size(max = 100) String city,
            @Size(max = 100) String region,
            @Size(max = 100) String area,
            @NotBlank @Size(max = 300) String addressLine1,
            @Size(max = 300) String addressLine2,
            @Size(max = 20) String zipCode,
            Boolean isDefault) {
    }

    public record UpdateAddressRequest(
            @Pattern(regexp = TYPES) String addressType,
            @Size(min = 1, max = 120) String firstName,
            @Size(min = 1, max = 120) String lastName,
            @Size(min = 1, max = 30) String phone,
            @Email @Size(max = 320) String email,
            @Size(max = 200) String company,
            @Size(min = 1, max = 100) String country,
            @Size(min = 1, max = 100) String city,
            @Size(max = 100) String region,
            @Size(max = 100) String area,
            @Size(min = 1, max = 300) String addressLine1,
            @Size(max = 300) String addressLine2,
            @Size(max = 20) String zipCode,
            Boolean isDefault) {
    }

    private final CustomerAddressService addresses;

    @GetMapping
    @Operation(summary = "My addresses, default first.")
    public ResponseEntity<SuccessResponse<List<Address>>> list(Authentication auth) {
        return ResponseEntity.ok(SuccessResponse.of("Addresses retrieved successfully", addresses.list(user(auth))));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Add an address; the first one becomes the default.")
    public ResponseEntity<SuccessResponse<Address>> create(Authentication auth, @Valid @RequestBody CreateAddressRequest r) {
        Map<String, String> f = fields(r.addressType(), r.firstName(), r.lastName(), r.phone(), r.email(), r.company(),
                r.country(), r.city(), r.region(), r.area(), r.addressLine1(), r.addressLine2(), r.zipCode());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(SuccessResponse.of("Address created successfully", addresses.create(user(auth), f, r.isDefault())));
    }

    @PatchMapping(value = ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update; isDefault=true makes it the default.")
    public ResponseEntity<SuccessResponse<Address>> update(Authentication auth, @PathVariable UUID id,
                                                           @Valid @RequestBody UpdateAddressRequest r) {
        Map<String, String> f = fields(r.addressType(), r.firstName(), r.lastName(), r.phone(), r.email(), r.company(),
                r.country(), r.city(), r.region(), r.area(), r.addressLine1(), r.addressLine2(), r.zipCode());
        return ResponseEntity.ok(SuccessResponse.of("Address updated successfully", addresses.update(user(auth), id, f, r.isDefault())));
    }

    @DeleteMapping(ID)
    @Operation(summary = "Delete one of my addresses.")
    public ResponseEntity<SuccessResponse<Void>> delete(Authentication auth, @PathVariable UUID id) {
        addresses.delete(user(auth), id);
        return ResponseEntity.ok(SuccessResponse.of("Address deleted successfully", null));
    }

    /** Sent fields only; blank optional text is stored as null. */
    private static Map<String, String> fields(String addressType, String firstName, String lastName, String phone,
                                              String email, String company, String country, String city,
                                              String region, String area, String line1, String line2, String zip) {
        Map<String, String> m = new HashMap<>();
        put(m, "addressType", addressType);
        put(m, "firstName", firstName);
        put(m, "lastName", lastName);
        put(m, "phone", phone);
        put(m, "email", email);
        put(m, "company", company);
        put(m, "country", country);
        put(m, "city", city);
        put(m, "region", region);
        put(m, "area", area);
        put(m, "addressLine1", line1);
        put(m, "addressLine2", line2);
        put(m, "zipCode", zip);
        return CustomerAddressService.known(m);
    }

    private static void put(Map<String, String> m, String key, String value) {
        if (value == null) return;
        String v = value.trim();
        m.put(key, v.isEmpty() ? null : v);
    }

    private static UUID user(Authentication auth) {
        return UUID.fromString(auth.getName());
    }
}
