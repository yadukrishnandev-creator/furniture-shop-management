
package com.furnitureshop.quotation;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/quotations")
public class QuotationController {

    private final QuotationService quotationService;

    public QuotationController(QuotationService quotationService) {
        this.quotationService = quotationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public QuotationResponse create(
            @Valid @RequestBody CreateQuotationRequest request,
            Authentication authentication) {

        return quotationService.create(
                request,
                authentication.getName()
        );
    }

    @GetMapping
    public Page<QuotationResponse> list(
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) QuotationStatus status,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate createdFrom,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate createdTo,
            @PageableDefault(size = 20, sort = "createdAt")
            Pageable pageable,
            Authentication authentication) {

        return quotationService.list(
                branchId,
                status,
                customerId,
                createdFrom,
                createdTo,
                pageable,
                authentication.getName()
        );
    }

    @GetMapping("/{quotationId}")
    public QuotationResponse get(
            @PathVariable Long quotationId,
            @RequestParam(required = false) Long branchId,
            Authentication authentication) {

        return quotationService.get(
                quotationId,
                branchId,
                authentication.getName()
        );
    }

    @PutMapping("/{quotationId}")
    public QuotationResponse update(
            @PathVariable Long quotationId,
            @Valid @RequestBody UpdateQuotationRequest request,
            Authentication authentication) {

        return quotationService.update(
                quotationId,
                request,
                authentication.getName()
        );
    }

    @PostMapping("/{quotationId}/items")
    public QuotationResponse addItem(
            @PathVariable Long quotationId,
            @Valid @RequestBody AddQuotationItemRequest request,
            Authentication authentication) {

        return quotationService.addItem(
                quotationId,
                request,
                authentication.getName()
        );
    }

    @PutMapping("/{quotationId}/items/{itemId}")
    public QuotationResponse updateItem(
            @PathVariable Long quotationId,
            @PathVariable Long itemId,
            @Valid @RequestBody UpdateQuotationItemRequest request,
            Authentication authentication) {

        return quotationService.updateItem(
                quotationId,
                itemId,
                request,
                authentication.getName()
        );
    }

    @DeleteMapping("/{quotationId}/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeItem(
            @PathVariable Long quotationId,
            @PathVariable Long itemId,
            @RequestParam Long version,
            Authentication authentication) {

        quotationService.removeItem(
                quotationId,
                itemId,
                version,
                authentication.getName()
        );
    }

    @PostMapping("/{quotationId}/send")
    public QuotationResponse send(
            @PathVariable Long quotationId,
            Authentication authentication) {

        return quotationService.send(
                quotationId,
                authentication.getName()
        );
    }

    @PostMapping("/{quotationId}/accept")
    public QuotationResponse accept(
            @PathVariable Long quotationId,
            Authentication authentication) {

        return quotationService.accept(
                quotationId,
                authentication.getName()
        );
    }

    @PostMapping("/{quotationId}/reject")
    public QuotationResponse reject(
            @PathVariable Long quotationId,
            Authentication authentication) {

        return quotationService.reject(
                quotationId,
                authentication.getName()
        );
    }

    @PostMapping("/{quotationId}/cancel")
    public QuotationResponse cancel(
            @PathVariable Long quotationId,
            Authentication authentication) {

        return quotationService.cancel(
                quotationId,
                authentication.getName()
        );
    }

    @PostMapping("/{quotationId}/convert-to-sales-order")
    public QuotationResponse convertToSalesOrder(
            @PathVariable Long quotationId,
            Authentication authentication) {

        return quotationService.convertToSalesOrder(
                quotationId,
                authentication.getName()
        );
    }
}
