package com.furnitureshop.inventory;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.dao.DataAccessException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.UUID;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
class InventoryServiceRollbackIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private InventoryWorkflowService workflowService;

    @Autowired
    private InventoryQueryService queryService;

    @MockitoSpyBean
    private InventoryTransactionRepository transactionRepository;

    @Test
    void auditInsertFailureRollsBackPersistedMaterialStock() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Long branchId = insert(
                "INSERT INTO branches (code, name, address) VALUES (?, ?, ?)",
                "IT" + suffix.substring(0, 6),
                "Inventory rollback " + suffix,
                "Test address"
        );
        Long userId = insert(
                "INSERT INTO users (username, password_hash, role, branch_id, active) "
                        + "VALUES (?, ?, 'BRANCH_MANAGER', ?, TRUE)",
                "inventory-test-" + suffix,
                "unused",
                branchId
        );
        Long materialId = insert(
                "INSERT INTO materials "
                        + "(name, brand, specification, unit, price, stock, branch_id, "
                        + "created_by, updated_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "Rollback material " + suffix,
                "Test brand",
                "Test specification",
                "unit",
                new BigDecimal("1.00"),
                new BigDecimal("10.000"),
                branchId,
                userId,
                userId
        );

        try {
            doThrow(new org.springframework.dao.DataIntegrityViolationException(
                    "simulated inventory transaction insert failure"
            )).when(transactionRepository)
                    .saveAndFlush(any(InventoryTransaction.class));

            assertThrows(
                    ResponseStatusException.class,
                    () -> inventoryService.stockIn(
                            branchId,
                            materialId,
                            new BigDecimal("2.000"),
                            InventoryReferenceType.PURCHASE_RECEIPT,
                            999L,
                            "inventory-test-" + suffix
                    )
            );

            BigDecimal persistedStock = jdbcTemplate.queryForObject(
                    "SELECT stock FROM materials WHERE id = ? AND branch_id = ?",
                    BigDecimal.class,
                    materialId,
                    branchId
            );
            assertEquals(new BigDecimal("10.000"), persistedStock);

            assertThrows(
                    DataAccessException.class,
                    () -> jdbcTemplate.update(
                            "INSERT INTO inventory_transactions "
                                    + "(branch_id, material_id, transaction_type, quantity, "
                                    + "previous_stock, new_stock, reference_type, reason, "
                                    + "created_by) VALUES (?, ?, 'ADJUSTMENT', ?, ?, ?, "
                                    + "'MANUAL_ADJUSTMENT', ?, ?)",
                            branchId,
                            materialId,
                            new BigDecimal("1.000"),
                            new BigDecimal("10.000"),
                            new BigDecimal("11.000"),
                            "   ",
                            userId
                    )
            );
        } finally {
            jdbcTemplate.update(
                    "DELETE FROM materials WHERE id = ? AND branch_id = ?",
                    materialId,
                    branchId
            );
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
            jdbcTemplate.update("DELETE FROM branches WHERE id = ?", branchId);
        }
    }

    @Test
    void issueAndAdjustmentPersistStockSnapshotsAndRejectNegativeBalances() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Long branchId = insert(
                "INSERT INTO branches (code, name, address) VALUES (?, ?, ?)",
                "IM" + suffix.substring(0, 6),
                "Inventory movement " + suffix,
                "Test address"
        );
        String username = "inventory-movement-" + suffix;
        Long userId = insert(
                "INSERT INTO users (username, password_hash, role, branch_id, active) "
                        + "VALUES (?, ?, 'BRANCH_MANAGER', ?, TRUE)",
                username,
                "unused",
                branchId
        );
        Long materialId = insert(
                "INSERT INTO materials "
                        + "(name, brand, specification, unit, price, stock, reorder_level, "
                        + "branch_id, created_by, updated_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "Movement material " + suffix,
                "Test brand",
                "Test specification",
                "unit",
                new BigDecimal("1.00"),
                new BigDecimal("10.000"),
                new BigDecimal("6.000"),
                branchId,
                userId,
                userId
        );

        try {
            inventoryService.stockOut(
                    branchId,
                    materialId,
                    new BigDecimal("3.000"),
                    null,
                    null,
                    username
            );
            inventoryService.adjustStock(
                    branchId,
                    materialId,
                    new BigDecimal("-2.000"),
                    "Physical count correction",
                    username
            );

            assertEquals(
                    new BigDecimal("5.000"),
                    jdbcTemplate.queryForObject(
                            "SELECT stock FROM materials WHERE id = ?",
                            BigDecimal.class,
                            materialId
                    )
            );

            List<MovementSnapshot> movements = jdbcTemplate.query(
                    "SELECT transaction_type, quantity, previous_stock, new_stock, reason "
                            + "FROM inventory_transactions WHERE material_id = ? "
                            + "ORDER BY id",
                    (rs, rowNum) -> new MovementSnapshot(
                            rs.getString("transaction_type"),
                            rs.getBigDecimal("quantity"),
                            rs.getBigDecimal("previous_stock"),
                            rs.getBigDecimal("new_stock"),
                            rs.getString("reason")
                    ),
                    materialId
            );
            assertEquals(List.of(
                    new MovementSnapshot(
                            "STOCK_OUT",
                            new BigDecimal("3.000"),
                            new BigDecimal("10.000"),
                            new BigDecimal("7.000"),
                            null
                    ),
                    new MovementSnapshot(
                            "ADJUSTMENT",
                            new BigDecimal("2.000"),
                            new BigDecimal("7.000"),
                            new BigDecimal("5.000"),
                            "Physical count correction"
                    )
            ), movements);

            assertThrows(
                    ResponseStatusException.class,
                    () -> inventoryService.stockOut(
                            branchId,
                            materialId,
                            new BigDecimal("5.001"),
                            null,
                            null,
                            username
                    )
            );
            assertThrows(
                    ResponseStatusException.class,
                    () -> inventoryService.adjustStock(
                            branchId,
                            materialId,
                            new BigDecimal("-5.001"),
                            "Negative count correction",
                            username
                    )
            );
            assertEquals(2, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM inventory_transactions WHERE material_id = ?",
                    Integer.class,
                    materialId
            ));
            assertEquals(
                    new BigDecimal("5.000"),
                    jdbcTemplate.queryForObject(
                            "SELECT stock FROM materials WHERE id = ?",
                            BigDecimal.class,
                            materialId
                    )
            );
        } finally {
            jdbcTemplate.update(
                    "DELETE FROM inventory_transactions WHERE material_id = ?",
                    materialId
            );
            jdbcTemplate.update("DELETE FROM materials WHERE id = ?", materialId);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
            jdbcTemplate.update("DELETE FROM branches WHERE id = ?", branchId);
        }
    }

    @Test
    void movementResponsesAndHistoryContainThePersistedDatabaseTimestamp() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Long branchId = insert(
                "INSERT INTO branches (code, name, address) VALUES (?, ?, ?)",
                "IT" + suffix.substring(0, 6),
                "Inventory timestamp " + suffix,
                "Test address"
        );
        String username = "inventory-timestamp-" + suffix;
        Long userId = insert(
                "INSERT INTO users (username, password_hash, role, branch_id, active) "
                        + "VALUES (?, ?, 'BRANCH_MANAGER', ?, TRUE)",
                username,
                "unused",
                branchId
        );
        Long materialId = insert(
                "INSERT INTO materials "
                        + "(name, brand, specification, unit, price, stock, reorder_level, "
                        + "branch_id, created_by, updated_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "Timestamp material " + suffix,
                "Test brand",
                "Test specification",
                "unit",
                new BigDecimal("1.00"),
                new BigDecimal("10.000"),
                new BigDecimal("0.000"),
                branchId,
                userId,
                userId
        );

        try {
            InventoryTransaction stockIn = inventoryService.stockIn(
                    branchId,
                    materialId,
                    new BigDecimal("1.000"),
                    InventoryReferenceType.PURCHASE_RECEIPT,
                    8801L,
                    username
            );
            assertNotNull(stockIn.getCreatedAt());

            InventoryMovementResponse stockOut = workflowService.issueMaterial(
                    new MaterialIssueRequest(
                            branchId,
                            materialId,
                            new BigDecimal("2.000")
                    ),
                    username
            );
            assertNotNull(stockOut.createdAt());

            InventoryMovementResponse adjustment = workflowService.adjustStock(
                    new InventoryAdjustmentRequest(
                            branchId,
                            materialId,
                            new BigDecimal("3.000"),
                            "Timestamp test correction"
                    ),
                    username
            );
            assertNotNull(adjustment.createdAt());

            var history = queryService.transactions(
                    branchId,
                    materialId,
                    null,
                    LocalDate.now(),
                    LocalDate.now(),
                    PageRequest.of(0, 10),
                    username
            );
            assertEquals(3, history.getTotalElements());
            for (InventoryMovementResponse response : List.of(
                    InventoryMovementResponse.from(stockIn),
                    stockOut,
                    adjustment
            )) {
                InventoryMovementResponse historyEntry = history.getContent().stream()
                        .filter(item -> item.id().equals(response.id()))
                        .findFirst()
                        .orElseThrow();
                assertEquals(response.createdAt(), historyEntry.createdAt());

                var persistedAt = jdbcTemplate.queryForObject(
                        "SELECT created_at FROM inventory_transactions WHERE id = ?",
                        java.time.LocalDateTime.class,
                        response.id()
                );
                assertEquals(persistedAt, historyEntry.createdAt());
            }
        } finally {
            jdbcTemplate.update(
                    "DELETE FROM inventory_transactions WHERE material_id = ?",
                    materialId
            );
            jdbcTemplate.update("DELETE FROM materials WHERE id = ?", materialId);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
            jdbcTemplate.update("DELETE FROM branches WHERE id = ?", branchId);
        }
    }

    private Long insert(String sql, Object... parameters) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    sql,
                    Statement.RETURN_GENERATED_KEYS
            );
            for (int index = 0; index < parameters.length; index++) {
                statement.setObject(index + 1, parameters[index]);
            }
            return statement;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    private record MovementSnapshot(
            String type,
            BigDecimal quantity,
            BigDecimal previousStock,
            BigDecimal newStock,
            String reason
    ) {
    }
}
