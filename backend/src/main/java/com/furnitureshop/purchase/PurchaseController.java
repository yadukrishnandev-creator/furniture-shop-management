package com.furnitureshop.purchase;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
import java.util.List;

@RestController
@RequestMapping("/api/purchases")
public class PurchaseController {

    private final PurchaseService purchaseService;
    private final PurchaseReceiptService receiptService;
    private final PurchasePaymentService paymentService;

    public PurchaseController(
            PurchaseService purchaseService,
            PurchaseReceiptService receiptService,
            PurchasePaymentService paymentService
    ) {
        this.purchaseService = purchaseService;
        this.receiptService = receiptService;
        this.paymentService = paymentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseResponse create(
            @Valid @RequestBody CreatePurchaseRequest request,
            Principal principal
    ) {
        return purchaseService.create(request, principal.getName());
    }

    @GetMapping
    public Page<PurchaseResponse> list(
            @RequestParam(value = "branchId", required = false) Long branchId,
            Pageable pageable,
            Principal principal
    ) {
        return purchaseService.list(branchId, pageable, principal.getName());
    }

    @GetMapping("/{id}")
    public PurchaseResponse get(
            @PathVariable("id") Long id,
            @RequestParam(value = "branchId", required = false) Long branchId,
            Principal principal
    ) {
        return purchaseService.get(id, branchId, principal.getName());
    }

    @PutMapping("/{id}")
    public PurchaseResponse update(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdatePurchaseRequest request,
            Principal principal
    ) {
        return purchaseService.update(id, request, principal.getName());
    }

    @PostMapping("/{id}/items")
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseItemResponse addItem(
            @PathVariable("id") Long id,
            @Valid @RequestBody AddPurchaseItemRequest request,
            Principal principal
    ) {
        return purchaseService.addItem(id, request, principal.getName());
    }

    @PutMapping("/{purchaseId}/items/{itemId}")
    public PurchaseItemResponse updateItem(
            @PathVariable("purchaseId") Long purchaseId,
            @PathVariable("itemId") Long itemId,
            @Valid @RequestBody UpdatePurchaseItemRequest request,
            Principal principal
    ) {
        return purchaseService.updateItem(
                purchaseId,
                itemId,
                request,
                principal.getName()
        );
    }

    @DeleteMapping("/{purchaseId}/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteItem(
            @PathVariable("purchaseId") Long purchaseId,
            @PathVariable("itemId") Long itemId,
            @RequestParam("version") Long version,
            Principal principal
    ) {
        purchaseService.deleteItem(
                purchaseId,
                itemId,
                version,
                principal.getName()
        );
    }

    @PostMapping("/{id}/order")
    public PurchaseResponse placeOrder(
            @PathVariable("id") Long id,
            Principal principal
    ) {
        return purchaseService.placeOrder(id, principal.getName());
    }

    @PostMapping("/{id}/cancel")
    public PurchaseResponse cancel(
            @PathVariable("id") Long id,
            Principal principal
    ) {
        return purchaseService.cancel(id, principal.getName());
    }

    @PostMapping("/{id}/receipts")
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseReceiptResponse receive(
            @PathVariable("id") Long id,
            @Valid @RequestBody ReceivePurchaseRequest request,
            Principal principal
    ) {
        return receiptService.receive(id, request, principal.getName());
    }

    @GetMapping("/{id}/receipts")
    public List<PurchaseReceiptResponse> listReceipts(
            @PathVariable("id") Long id,
            @RequestParam(value = "branchId", required = false) Long branchId,
            Principal principal
    ) {
        return receiptService.list(id, branchId, principal.getName());
    }

    @PostMapping("/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public PurchasePaymentResponse createPayment(
            @PathVariable("id") Long id,
            @Valid @RequestBody CreatePurchasePaymentRequest request,
            Principal principal
    ) {
        return paymentService.create(id, request, principal.getName());
    }

    @GetMapping("/{id}/payments")
    public List<PurchasePaymentResponse> listPayments(
            @PathVariable("id") Long id,
            @RequestParam(value = "branchId", required = false) Long branchId,
            Principal principal
    ) {
        return paymentService.list(id, branchId, principal.getName());
    }
}
