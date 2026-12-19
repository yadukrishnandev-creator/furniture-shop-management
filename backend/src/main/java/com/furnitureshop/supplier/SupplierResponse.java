package com.furnitureshop.supplier;

import java.time.LocalDateTime;

public record SupplierResponse(
        Long id,
        String name,
        String contactPerson,
        String phone,
        String email,
        String address,
        Long branchId,
        boolean active,
        String createdBy,
        String updatedBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long version
) {

    public static SupplierResponse from(Supplier supplier) {
        return new SupplierResponse(
                supplier.getId(),
                supplier.getName(),
                supplier.getContactPerson(),
                supplier.getPhone(),
                supplier.getEmail(),
                supplier.getAddress(),
                supplier.getBranch().getId(),
                supplier.isActive(),
                supplier.getCreatedBy().getUsername(),
                supplier.getUpdatedBy().getUsername(),
                supplier.getCreatedAt(),
                supplier.getUpdatedAt(),
                supplier.getVersion()
        );
    }
}
