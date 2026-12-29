package com.familiemunshi.service.filters;

import com.familiemunshi.service.enums.SupplierState;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;

@Getter
@Setter
public class FindAllSuppliersFilter {

    @Schema(description = "Search name, ID, email, address, country, product type, port", requiredMode = NOT_REQUIRED)
    private String search;

    @Schema(description = "Filter by state", requiredMode = NOT_REQUIRED, allowableValues = {"APPROVED", "PENDING", "INACTIVE"})
    private SupplierState state;
}
