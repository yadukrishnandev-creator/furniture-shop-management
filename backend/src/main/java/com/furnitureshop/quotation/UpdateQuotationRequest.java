
package com.furnitureshop.quotation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateQuotationRequest(
        LocalDate validUntil,
        @Size(max = 1000) String notes,
        @NotNull @Positive Long version
) {
}
