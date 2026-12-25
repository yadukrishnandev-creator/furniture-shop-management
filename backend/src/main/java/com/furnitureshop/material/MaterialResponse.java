package com.furnitureshop.material;

import java.math.BigDecimal;

public record MaterialResponse(

        Long id,
        String name,
        String brand,
        String specification,
        String unit,
        BigDecimal price,
        BigDecimal stock,
        BigDecimal reorderLevel,
        Long branchId,
        String branchName,
        Long version

) {

    public static MaterialResponse from(Material material) {

        return new MaterialResponse(
                material.getId(),
                material.getName(),
                material.getBrand(),
                material.getSpecification(),
                material.getUnit(),
                material.getPrice(),
                material.getStock(),
                material.getReorderLevel(),
                material.getBranch().getId(),
                material.getBranch().getName(),
                material.getVersion()
        );
    }
}