package com.furnitureshop.sales;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SalesInvoiceResponse(
        Long id,
        Long salesOrderId,
        Long branchId,
        String invoiceNumber,
        String fiscalPeriod,
        long sequenceNumber,
        String currency,
        String branchCode,
        String branchName,
        String branchAddress,
        String customerName,
        String customerPhone,
        String customerEmail,
        String customerAddress,
        BigDecimal subtotal,
        BigDecimal discountTotal,
        BigDecimal taxTotal,
        BigDecimal grandTotal,
        String issuedBy,
        LocalDateTime issuedAt,
        List<SalesInvoiceItemResponse> items
) {
    static SalesInvoiceResponse from(SalesInvoice invoice, List<SalesInvoiceItem> items) {
        return new SalesInvoiceResponse(
                invoice.getId(),
                invoice.getSalesOrderId(),
                invoice.getBranchId(),
                invoice.getInvoiceNumber(),
                invoice.getFiscalPeriod(),
                invoice.getSequenceNumber(),
                invoice.getCurrency(),
                invoice.getBranchCodeSnapshot(),
                invoice.getBranchNameSnapshot(),
                invoice.getBranchAddressSnapshot(),
                invoice.getCustomerNameSnapshot(),
                invoice.getCustomerPhoneSnapshot(),
                invoice.getCustomerEmailSnapshot(),
                invoice.getCustomerAddressSnapshot(),
                invoice.getSubtotal(),
                invoice.getDiscountTotal(),
                invoice.getTaxTotal(),
                invoice.getGrandTotal(),
                invoice.getIssuedBy().getUsername(),
                invoice.getIssuedAt(),
                items.stream().map(SalesInvoiceItemResponse::from).toList()
        );
    }
}
