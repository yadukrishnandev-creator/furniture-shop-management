package com.furnitureshop.inventory;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.material.Material;
import com.furnitureshop.user.Role;
import com.furnitureshop.user.User;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InventoryWorkflowServiceTest {

    private static Validator validator;
    private static ValidatorFactory validatorFactory;

    @BeforeAll
    static void createValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
    }

    @Test
    void adjustmentWorkflowReturnsAuditSnapshotsAndDelegatesOnce() {
        InventoryService inventoryService = mock(InventoryService.class);
        InventoryWorkflowService workflowService =
                new InventoryWorkflowService(inventoryService);
        InventoryTransaction transaction = transaction();
        when(inventoryService.adjustStock(
                1L, 10L, new BigDecimal("-2.000"), "Cycle count", "manager"
        )).thenReturn(transaction);

        InventoryMovementResponse result = workflowService.adjustStock(
                new InventoryAdjustmentRequest(
                        1L,
                        10L,
                        new BigDecimal("-2.000"),
                        "Cycle count"
                ),
                "manager"
        );

        assertEquals(20L, result.id());
        assertEquals(InventoryTransactionType.ADJUSTMENT, result.transactionType());
        assertEquals(new BigDecimal("10.000"), result.previousStock());
        assertEquals(new BigDecimal("8.000"), result.newStock());
        verify(inventoryService).adjustStock(
                1L, 10L, new BigDecimal("-2.000"), "Cycle count", "manager"
        );
    }

    @Test
    void issueWorkflowDelegatesToStockOutAndReturnsAuditRecord() {
        InventoryService inventoryService = mock(InventoryService.class);
        InventoryWorkflowService workflowService =
                new InventoryWorkflowService(inventoryService);
        InventoryTransaction transaction = transaction();
        when(inventoryService.stockOut(
                1L, 10L, new BigDecimal("2.000"), null, null, "manager"
        )).thenReturn(transaction);

        InventoryMovementResponse result = workflowService.issueMaterial(
                new MaterialIssueRequest(1L, 10L, new BigDecimal("2.000")),
                "manager"
        );

        assertEquals(transaction.getId(), result.id());
        assertEquals(transaction.getPreviousStock(), result.previousStock());
        assertEquals(transaction.getNewStock(), result.newStock());
        verify(inventoryService).stockOut(
                1L, 10L, new BigDecimal("2.000"), null, null, "manager"
        );
    }

    @Test
    void adjustmentRequestRejectsZeroQuantityAndBlankReason() {
        Set<?> violations = validator.validate(new InventoryAdjustmentRequest(
                1L,
                10L,
                BigDecimal.ZERO,
                " \t "
        ));

        assertEquals(1, violations.size());
        assertTrue(violations.stream()
                .anyMatch(violation -> violation.toString().contains("reason")));
    }

    @Test
    void issueRequestRequiresPositiveQuantityAndValidIds() {
        Set<?> violations = validator.validate(new MaterialIssueRequest(
                0L,
                10L,
                BigDecimal.ZERO
        ));

        assertEquals(2, violations.size());
    }

    @Test
    void nullWorkflowRequestsAreRejectedAsBadRequests() {
        InventoryWorkflowService workflowService =
                new InventoryWorkflowService(mock(InventoryService.class));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> workflowService.issueMaterial(null, "manager")
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    private static InventoryTransaction transaction() {
        Branch branch = new Branch("TST", "Test Branch", "Test address");
        setId(branch, 1L);
        User user = new User("manager", "hash", Role.BRANCH_MANAGER, branch);
        Material material = new Material(
                "Pine",
                "WoodCo",
                "Grade A",
                "kg",
                new BigDecimal("4.00"),
                branch,
                user
        );
        setId(material, 10L);

        InventoryTransaction transaction = new InventoryTransaction(
                branch,
                material,
                InventoryTransactionType.ADJUSTMENT,
                new BigDecimal("2.000"),
                new BigDecimal("10.000"),
                new BigDecimal("8.000"),
                InventoryReferenceType.MANUAL_ADJUSTMENT,
                null,
                "Cycle count",
                user
        );
        setId(transaction, 20L);
        return transaction;
    }

    private static void setId(Object entity, Long id) {
        try {
            var idField = entity.getClass().getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(entity, id);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }
}
