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

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
