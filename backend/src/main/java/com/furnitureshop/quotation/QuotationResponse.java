
package com.furnitureshop.quotation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record QuotationResponse(
        Long id,
        Long branchId,
        Long customerId,
        String quotationNumber,
        QuotationStatus status,
        LocalDate validUntil,
        String currency,
        BigDecimal subtotal,
        BigDecimal discountTotal,
        BigDecimal taxTotal,
        BigDecimal grandTotal,
        String notes,
        Long convertedSalesOrderId,
        List<QuotationItemResponse> items,
        String createdBy,
        String updatedBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long version
) {
    static QuotationResponse from(
            Quotation quotation,
            List<QuotationItem> items
    ) {
        return new QuotationResponse(
                quotation.getId(),
                quotation.getBranchId(),
                quotation.getCustomerId(),
                quotation.getQuotationNumber(),
                quotation.getStatus(),
                quotation.getValidUntil(),
                quotation.getCurrency(),
                quotation.getSubtotal(),
                quotation.getDiscountTotal(),
                quotation.getTaxTotal(),
                quotation.getGrandTotal(),
                quotation.getNotes(),
                quotation.getConvertedSalesOrder() == null
                        ? null
                        : quotation.getConvertedSalesOrder().getId(),
                items.stream().map(QuotationItemResponse::from).toList(),
                quotation.getCreatedBy().getUsername(),
                quotation.getUpdatedBy().getUsername(),
                quotation.getCreatedAt(),
                quotation.getUpdatedAt(),
                quotation.getVersion()
        );
    }
}
