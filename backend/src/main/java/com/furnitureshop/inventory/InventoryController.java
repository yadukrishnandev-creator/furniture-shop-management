package com.furnitureshop.inventory;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryQueryService queryService;
    private final InventoryWorkflowService workflowService;

    public InventoryController(
            InventoryQueryService queryService,
            InventoryWorkflowService workflowService
    ) {
        this.queryService = queryService;
        this.workflowService = workflowService;
    }

    @GetMapping
    public Page<InventoryMaterialResponse> inventory(
            @RequestParam(value = "branchId", required = false) Long branchId,
            @PageableDefault(size = 20, sort = "name") Pageable pageable,
            Principal principal
    ) {
        return queryService.inventory(branchId, pageable, principal.getName());
    }

    @GetMapping("/{materialId}")
    public InventoryMaterialResponse material(
            @PathVariable Long materialId,
            @RequestParam(value = "branchId", required = false) Long branchId,
            Principal principal
    ) {
        return queryService.material(materialId, branchId, principal.getName());
    }

    @GetMapping("/transactions")
    public Page<InventoryMovementResponse> transactions(
            @RequestParam(value = "branchId", required = false) Long branchId,
            @RequestParam(value = "materialId", required = false) Long materialId,
            @RequestParam(value = "transactionType", required = false)
                    InventoryTransactionType transactionType,
            @RequestParam(value = "fromDate", required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @PageableDefault(size = 20) Pageable pageable,
            Principal principal
    ) {
        return queryService.transactions(
                branchId,
                materialId,
                transactionType,
                fromDate,
                toDate,
                pageable,
                principal.getName()
        );
    }

    @GetMapping("/low-stock")
    public Page<InventoryMaterialResponse> lowStock(
            @RequestParam(value = "branchId", required = false) Long branchId,
            @PageableDefault(size = 20, sort = "name") Pageable pageable,
            Principal principal
    ) {
        return queryService.lowStock(branchId, pageable, principal.getName());
    }

    @PostMapping("/adjust")
    public InventoryMovementResponse adjust(
            @Valid @RequestBody InventoryAdjustmentRequest request,
            Principal principal
    ) {
        return workflowService.adjustStock(request, principal.getName());
    }

    @PostMapping("/issue")
    public InventoryMovementResponse issue(
            @Valid @RequestBody MaterialIssueRequest request,
            Principal principal
    ) {
        return workflowService.issueMaterial(request, principal.getName());
    }
}
