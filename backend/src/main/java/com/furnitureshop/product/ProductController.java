package com.furnitureshop.product;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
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
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(
            @Valid @RequestBody CreateProductRequest request,
            Principal principal
    ) {
        return productService.create(request, principal.getName());
    }

    @GetMapping
    public List<ProductResponse> list(
            @RequestParam(value = "branchId", required = false) Long branchId,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "category", required = false) ProductCategory category,
            Principal principal
    ) {
        return productService.list(
                branchId,
                search,
                category,
                principal.getName()
        );
    }

    @GetMapping("/{id}")
    public ProductResponse get(
            @PathVariable Long id,
            @RequestParam(value = "branchId", required = false) Long branchId,
            Principal principal
    ) {
        return productService.get(id, branchId, principal.getName());
    }

    @PutMapping("/{id}")
    public ProductResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateProductRequest request,
            Principal principal
    ) {
        return productService.update(id, request, principal.getName());
    }

    @PatchMapping("/{id}/status")
    public ProductResponse setActive(
            @PathVariable Long id,
            @Valid @RequestBody ProductStatusRequest request,
            Principal principal
    ) {
        return productService.setActive(id, request, principal.getName());
    }

    @PostMapping("/{productId}/branches/{branchId}")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductBranchAssignmentResponse assignToBranch(
            @PathVariable Long productId,
            @PathVariable Long branchId,
            Principal principal
    ) {
        return productService.assignToBranch(
                productId,
                branchId,
                principal.getName()
        );
    }
}
