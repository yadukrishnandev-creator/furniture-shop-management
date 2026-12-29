
package com.furnitureshop.sales;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/sales/orders/{orderId}/fulfilments")
public class SalesFulfilmentController {

    private final SalesOrderService salesOrderService;

    public SalesFulfilmentController(SalesOrderService salesOrderService) {
        this.salesOrderService = salesOrderService;
    }

    @PostMapping
    public ResponseEntity<SalesFulfilmentResponse> createFulfilment(
            @PathVariable Long orderId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateSalesFulfilmentRequest request,
            Principal principal
    ) {
        SalesFulfilmentResponse response = salesOrderService.fulfil(
                orderId,
                request,
                idempotencyKey,
                principal.getName()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<SalesFulfilmentResponse>> getFulfilmentHistory(
            @PathVariable Long orderId,
            @RequestParam(required = false) Long branchId,
            Principal principal
    ) {
        return ResponseEntity.ok(
                salesOrderService.fulfilmentHistory(
                        orderId,
                        branchId,
                        principal.getName()
                )
        );
    }

    @GetMapping("/{fulfilmentId}")
    public ResponseEntity<SalesFulfilmentResponse> getFulfilment(
            @PathVariable Long orderId,
            @PathVariable Long fulfilmentId,
            @RequestParam(required = false) Long branchId,
            Principal principal
    ) {
        return ResponseEntity.ok(
                salesOrderService.getFulfilment(
                        orderId,
                        fulfilmentId,
                        branchId,
                        principal.getName()
                )
        );
    }
}
