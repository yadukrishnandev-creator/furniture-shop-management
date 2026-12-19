package com.furnitureshop.supplier;

import jakarta.validation.Valid;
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
@RequestMapping("/api/suppliers")
public class SupplierController {

    private final SupplierService supplierService;

    public SupplierController(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    @GetMapping
    public List<SupplierResponse> getSuppliers(
            @RequestParam("branchId") Long branchId,
            Principal principal
    ) {
        return supplierService.getSuppliers(branchId, principal.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SupplierResponse createSupplier(
            @Valid @RequestBody CreateSupplierRequest request,
            Principal principal
    ) {
        return supplierService.createSupplier(request, principal.getName());
    }

    @GetMapping("/{id}")
    public SupplierResponse getSupplierById(
            @PathVariable("id") Long id,
            Principal principal
    ) {
        return supplierService.getSupplierById(id, principal.getName());
    }

    @PutMapping("/{id}")
    public SupplierResponse updateSupplier(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdateSupplierRequest request,
            Principal principal
    ) {
        return supplierService.updateSupplier(id, request, principal.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSupplier(
            @PathVariable("id") Long id,
            Principal principal
    ) {
        supplierService.deleteSupplier(id, principal.getName());
    }
}
