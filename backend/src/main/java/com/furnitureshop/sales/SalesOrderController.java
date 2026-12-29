package com.furnitureshop.sales;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;

import static org.springframework.format.annotation.DateTimeFormat.ISO;

@RestController
@RequestMapping("/api/sales/orders")
public class SalesOrderController {

    private final SalesOrderService salesOrderService;

    public SalesOrderController(SalesOrderService salesOrderService) {
        this.salesOrderService = salesOrderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SalesOrderResponse create(
            @Valid @RequestBody CreateSalesOrderRequest request,
            Principal principal
    ) {
        return salesOrderService.create(request, principal.getName());
    }

    @GetMapping
    public Page<SalesOrderResponse> list(
            @RequestParam(value = "branchId", required = false) Long branchId,
            @RequestParam(value = "status", required = false) SalesOrderStatus status,
            @RequestParam(value = "customerId", required = false) Long customerId,
            @RequestParam(value = "createdFrom", required = false)
            @DateTimeFormat(iso = ISO.DATE) LocalDate createdFrom,
            @RequestParam(value = "createdTo", required = false)
            @DateTimeFormat(iso = ISO.DATE) LocalDate createdTo,
            Pageable pageable,
            Principal principal
    ) {
        return salesOrderService.list(
                branchId,
                status,
                customerId,
                createdFrom,
                createdTo,
                pageable,
                principal.getName()
        );
    }

    @GetMapping("/{id}")
    public SalesOrderResponse get(
            @PathVariable("id") Long id,
            @RequestParam(value = "branchId", required = false) Long branchId,
            Principal principal
    ) {
        return salesOrderService.get(id, branchId, principal.getName());
    }

    @PostMapping("/{id}/confirm")
    @ResponseStatus(HttpStatus.CREATED)
    public SalesInvoiceResponse confirm(
            @PathVariable("id") Long id,
            Principal principal
    ) {
        return salesOrderService.confirm(id, principal.getName());
    }

    @GetMapping("/{id}/invoice")
    public SalesInvoiceResponse getInvoiceForOrder(
            @PathVariable("id") Long id,
            @RequestParam(value = "branchId", required = false) Long branchId,
            Principal principal
    ) {
        return salesOrderService.getInvoiceForOrder(id, branchId, principal.getName());
    }

    @PutMapping("/{id}")
    public SalesOrderResponse update(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdateSalesOrderRequest request,
            Principal principal
    ) {
        return salesOrderService.update(id, request, principal.getName());
    }

    @PostMapping("/{id}/items")
    @ResponseStatus(HttpStatus.CREATED)
    public SalesOrderResponse addItem(
            @PathVariable("id") Long id,
            @Valid @RequestBody AddSalesOrderItemRequest request,
            Principal principal
    ) {
        return salesOrderService.addItem(id, request, principal.getName());
    }

    @PutMapping("/{orderId}/items/{itemId}")
    public SalesOrderResponse updateItem(
            @PathVariable("orderId") Long orderId,
            @PathVariable("itemId") Long itemId,
            @Valid @RequestBody UpdateSalesOrderItemRequest request,
            Principal principal
    ) {
        return salesOrderService.updateItem(
                orderId,
                itemId,
                request,
                principal.getName()
        );
    }

    @DeleteMapping("/{orderId}/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeItem(
            @PathVariable("orderId") Long orderId,
            @PathVariable("itemId") Long itemId,
            @RequestParam("version") Long version,
            Principal principal
    ) {
        salesOrderService.removeItem(orderId, itemId, version, principal.getName());
    }
}
