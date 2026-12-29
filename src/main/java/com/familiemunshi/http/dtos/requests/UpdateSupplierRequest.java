package com.familiemunshi.http.dtos.requests;

import com.familiemunshi.service.enums.SupplierState;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** Partial update: null keeps the current value; "" clears an optional text field. */
@Getter
@Setter
@Schema(name = "UpdateSupplierRequest", description = "Partial update of a supplier. Omitted or null fields are kept.")
public class UpdateSupplierRequest {

    @Size(max = 200, message = "Name cannot exceed 200 characters")
    private String name;

    @Email(message = "Email must be valid")
    @Size(max = 255)
    private String email;

    @Size(max = 50)
    private String contactNumber;

    @Size(max = 1000)
    private String address;

    @Size(max = 1000)
    private String address1;

    @Schema(allowableValues = {"APPROVED", "PENDING", "INACTIVE"})
    private SupplierState state;

    @Size(max = 100)
    private String country;

    @Size(max = 200)
    private String portOfOrigin;

    @Schema(description = "Comma separated product types", example = "Garment, Denim")
    @Size(max = 500)
    private String typeOfProduct;

    @Size(max = 50)
    private String businessPartnerType;

    private Boolean hasPlmAccess;

    @JsonProperty("isAgent")
    private Boolean isAgent;

    @JsonProperty("isSupplier")
    private Boolean isSupplier;

    private Boolean compliant;

    @Size(max = 200)
    private String branch;

    /** ISO-4217 code such as "USD" (any case; blank clears it). Enforced in the database since V44. */
    @Pattern(regexp = "^\\s*([A-Za-z]{3})?\\s*$", message = "Currency must be a 3-letter ISO-4217 code")
    private String currency;

    @DecimalMin(value = "0", message = "Commission cannot be negative")
    @DecimalMax(value = "100", message = "Commission cannot exceed 100")
    @Digits(integer = 3, fraction = 2)
    private BigDecimal commission;

    @PositiveOrZero
    private Integer minOrderQuantity;

    @DecimalMin(value = "0")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal minOrderSurcharge;

    @Size(max = 100)
    private String paymentTerms;

    @PositiveOrZero
    private Integer volumeCapacity;

    @Size(max = 100)
    private String leadTime;

    @PositiveOrZero
    private Integer initialMoq;

    @PositiveOrZero
    private Integer reorderMoq;
}
