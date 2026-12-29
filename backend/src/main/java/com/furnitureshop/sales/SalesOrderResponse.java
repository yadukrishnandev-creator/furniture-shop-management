package com.furnitureshop.sales;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SalesOrderResponse(
        Long id,
        Long branchId,
        Long customerId,
        SalesOrderStatus status,
        String currency,
        BigDecimal subtotal,
        BigDecimal discountTotal,
        BigDecimal taxTotal,
        BigDecimal grandTotal,
        String notes,
        List<SalesOrderItemResponse> items,
        String createdBy,
        String updatedBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long version
) {
    static SalesOrderResponse from(SalesOrder order, List<SalesOrderItem> items) {
        return new SalesOrderResponse(
                order.getId(),
                order.getBranchId(),
                order.getCustomerId(),
                order.getStatus(),
                order.getCurrency(),
                order.getSubtotal(),
                order.getDiscountTotal(),
                order.getTaxTotal(),
                order.getGrandTotal(),
                order.getNotes(),
                items.stream().map(SalesOrderItemResponse::from).toList(),
                order.getCreatedBy().getUsername(),
                order.getUpdatedBy().getUsername(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                order.getVersion()
        );
    }
}
