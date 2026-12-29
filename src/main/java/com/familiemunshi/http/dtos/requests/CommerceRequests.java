package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;
import java.util.Map;

public final class CommerceRequests {

    private CommerceRequests() {
    }

    @Schema(name = "PublishedStyleRequest", description = "IPublishedStyle as the website shows it.")
    public record PublishedStyleRequest(@NotNull @Size(max = 200) Map<String, Object> data) {
    }

    @Schema(name = "TeamwearCustomer")
    public record Customer(@NotBlank @Size(max = 200) String name, @Size(max = 1000) String recipientAddress,
                           @Size(max = 500) String warehouseLocation, @Size(max = 50) String contactNumber,
                           @NotBlank @Email @Size(max = 320) String email) {
    }

    @Schema(name = "TeamwearOrderLine")
    public record Line(@NotBlank @Size(max = 20) String articleId, @NotBlank @Size(max = 60) String colorway,
                       @Size(max = 200) String marketingName, @NotBlank @Size(max = 40) String size,
                       @NotNull @Min(1) @Max(100_000) Integer qty, @Size(max = 300) String title,
                       @Size(max = 300) String slug, @Size(max = 2000) String image,
                       @NotNull @DecimalMin("0") Double price) {
    }

    @Schema(name = "TeamwearOrderRequest", description = "Custom-Teamwear bulk order; the number is assigned by the server.")
    public record TeamwearOrderRequest(@Pattern(regexp = "^$|^\\d{4}-\\d{2}-\\d{2}$") String targetDate,
                                       @NotNull @Valid Customer customer,
                                       @NotNull @Size(min = 1, max = 300) List<@Valid @NotNull Line> lines) {
    }

    @Schema(name = "TeamwearOrderRef", description = "Order number + the email it was placed with.")
    public record OrderRef(@NotBlank @Size(max = 40) String number, @NotBlank @Size(max = 320) String email) {
    }

    @Schema(name = "TeamwearOrderLookupRequest")
    public record LookupRequest(@NotNull @Size(max = 100) List<@Valid @NotNull OrderRef> orders) {
    }

    @Schema(name = "TeamwearCancelRequest")
    public record CancelRequest(@NotBlank @Size(max = 320) String email) {
    }
}
