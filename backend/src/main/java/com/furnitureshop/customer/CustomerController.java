package com.furnitureshop.customer;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerResponse createCustomer(
            @Valid @RequestBody CreateCustomerRequest request,
            Principal principal
    ) {
        return customerService.createCustomer(request, principal.getName());
    }

    @GetMapping
    public List<CustomerResponse> getCustomersByBranch(
            @RequestParam("branchId") Long branchId,
            Principal principal
    ) {
        return customerService.getCustomersByBranch(branchId, principal.getName());
    }

    @GetMapping("/{id}")
    public CustomerResponse getCustomerById(
            @PathVariable("id") Long id,
            @RequestParam("branchId") Long branchId,
            Principal principal
    ) {
        return customerService.getCustomerById(id, branchId, principal.getName());
    }

    @PutMapping("/{id}")
    public CustomerResponse updateCustomer(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdateCustomerRequest request,
            Principal principal
    ) {
        return customerService.updateCustomer(id, request, principal.getName());
    }

    @GetMapping("/search")
    public List<CustomerResponse> searchCustomers(
            @RequestParam("branchId") Long branchId,
            @RequestParam("keyword") String keyword,
            Principal principal
    ) {
        return customerService.searchCustomers(
                branchId,
                keyword,
                principal.getName()
        );
    }

    @PatchMapping("/{id}/deactivate")
    public CustomerResponse deactivateCustomer(
            @PathVariable("id") Long id,
            @RequestParam("branchId") Long branchId,
            Principal principal
    ) {
        return customerService.deactivateCustomer(
                id,
                branchId,
                principal.getName()
        );
    }
}
