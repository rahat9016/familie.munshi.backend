package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Schema(name = "UpsertSupplierBankAccountRequest", description = "Supplier bank details (replaces the saved values).")
public class UpsertSupplierBankAccountRequest {

    @Size(max = 200)
    private String accountHolder;

    @Size(max = 64)
    private String accountNumber;

    @Size(max = 100)
    private String bankNumber;

    @Size(max = 200)
    private String bankName;

    @Size(max = 64)
    @Pattern(regexp = "^$|^[A-Za-z]{2}[0-9]{2}[A-Za-z0-9 ]{8,40}$", message = "IBAN format is invalid")
    private String iban;

    @Size(max = 50)
    @Pattern(regexp = "^$|^[A-Za-z]{6}[A-Za-z0-9]{2}([A-Za-z0-9]{3})?$", message = "SWIFT/BIC format is invalid")
    private String swift;
}
