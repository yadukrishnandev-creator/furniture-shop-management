package com.furnitureshop.sales;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/api/sales/invoices")
public class SalesInvoiceController {

    private final SalesOrderService salesOrderService;

    public SalesInvoiceController(SalesOrderService salesOrderService) {
        this.salesOrderService = salesOrderService;
    }

    @GetMapping("/{id}")
    public SalesInvoiceResponse get(
            @PathVariable("id") Long id,
            @RequestParam(value = "branchId", required = false) Long branchId,
            Principal principal
    ) {
        return salesOrderService.getInvoice(id, branchId, principal.getName());
    }
}
