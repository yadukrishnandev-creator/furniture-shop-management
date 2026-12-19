package com.furnitureshop.supplier;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record UpdateSupplierRequest(

        @NotBlank(message = "Supplier name is required")
        @Size(max = 120, message = "Name must not exceed 120 characters")
        String name,

        @NotBlank(message = "Contact person is required")
        @Size(max = 120, message = "Contact person must not exceed 120 characters")
        String contactPerson,

        @NotBlank(message = "Phone number is required")
        @Pattern(
                regexp = "^(?:\\+[1-9]\\d{7,13}|[1-9]\\d{7,14})$",
                message = "Phone number must be a valid international number"
        )
        String phone,

        @Email(message = "Email address is invalid")
        @Size(max = 150, message = "Email must not exceed 150 characters")
        String email,

        @NotBlank(message = "Address is required")
        @Size(max = 500, message = "Address must not exceed 500 characters")
        String address,

        @NotNull(message = "Version is required")
        @PositiveOrZero(message = "Version cannot be negative")
        Long version

) {
}
