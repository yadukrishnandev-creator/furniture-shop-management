package com.furnitureshop.inventory;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class InventoryWorkflowService {

    private final InventoryService inventoryService;

    public InventoryWorkflowService(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @Transactional
    public InventoryMovementResponse adjustStock(
            InventoryAdjustmentRequest request,
            String username
    ) {
        if (request == null) {
            throw badRequest("Adjustment request is required");
        }
        return InventoryMovementResponse.from(inventoryService.adjustStock(
                request.branchId(),
                request.materialId(),
                request.quantityChange(),
                request.reason(),
                username
        ));
    }

    @Transactional
    public InventoryMovementResponse issueMaterial(
            MaterialIssueRequest request,
            String username
    ) {
        if (request == null) {
            throw badRequest("Material issue request is required");
        }
        return InventoryMovementResponse.from(inventoryService.stockOut(
                request.branchId(),
                request.materialId(),
                request.quantity(),
                null,
                null,
                username
        ));
    }

    @Transactional
    public ProductInventoryMovementResponse productStockIn(
            ProductStockInRequest request,
            String username
    ) {
        if (request == null) {
            throw badRequest("Product stock-in request is required");
        }
        return ProductInventoryMovementResponse.from(inventoryService.productStockIn(
                request.branchId(),
                request.productId(),
                request.quantity(),
                request.referenceType(),
                request.referenceId(),
                username
        ));
    }

    @Transactional
    public ProductInventoryMovementResponse productStockOut(
            ProductStockOutRequest request,
            String username
    ) {
        if (request == null) {
            throw badRequest("Product stock-out request is required");
        }
        return ProductInventoryMovementResponse.from(inventoryService.productStockOut(
                request.branchId(),
                request.productId(),
                request.quantity(),
                request.referenceType(),
                request.referenceId(),
                username
        ));
    }

    @Transactional
    public ProductInventoryMovementResponse adjustProductStock(
            ProductStockAdjustmentRequest request,
            String username
    ) {
        if (request == null) {
            throw badRequest("Product stock adjustment request is required");
        }
        return ProductInventoryMovementResponse.from(inventoryService.adjustProductStock(
                request.branchId(),
                request.productId(),
                request.quantityChange(),
                request.reason(),
                username
        ));
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
