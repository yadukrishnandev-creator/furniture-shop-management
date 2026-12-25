package com.furnitureshop.inventory;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class InventoryQueryIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private InventoryQueryService queryService;

    @Test
    void inventoryLowStockBranchAuthorizationAndFilteredPagedHistoryWorkInDatabase() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Long branchId = insert(
                "INSERT INTO branches (code, name, address) VALUES (?, ?, ?)",
                "IQ" + suffix.substring(0, 6),
                "Inventory query " + suffix,
                "Test address"
        );
        Long otherBranchId = insert(
                "INSERT INTO branches (code, name, address) VALUES (?, ?, ?)",
                "IO" + suffix.substring(0, 6),
                "Other query " + suffix,
                "Test address"
        );
        Long managerId = insert(
                "INSERT INTO users (username, password_hash, role, branch_id, active) "
                        + "VALUES (?, ?, 'BRANCH_MANAGER', ?, TRUE)",
                "inventory-query-" + suffix,
                "unused",
                branchId
        );
        Long staffId = insert(
                "INSERT INTO users (username, password_hash, role, branch_id, active) "
                        + "VALUES (?, ?, 'STAFF', ?, TRUE)",
                "inventory-query-staff-" + suffix,
                "unused",
                branchId
        );
        Long adminId = insert(
                "INSERT INTO users (username, password_hash, role, branch_id, active) "
                        + "VALUES (?, ?, 'ADMIN', NULL, TRUE)",
                "inventory-query-admin-" + suffix,
                "unused"
        );
        Long lowStockId = insertMaterial(
                "Low stock " + suffix,
                branchId,
                managerId,
                new BigDecimal("2.000"),
                new BigDecimal("3.000")
        );
        Long regularStockId = insertMaterial(
                "Regular stock " + suffix,
                branchId,
                managerId,
                new BigDecimal("8.000"),
                new BigDecimal("3.000")
        );
        Long otherMaterialId = insertMaterial(
                "Other branch " + suffix,
                otherBranchId,
                adminId,
                new BigDecimal("1.000"),
                new BigDecimal("0.000")
        );

        insertTransaction(branchId, lowStockId, managerId, "STOCK_OUT", "SALE", 9901L);
        insertTransaction(branchId, lowStockId, managerId, "ADJUSTMENT", "MANUAL_ADJUSTMENT", null);

        String managerName = "inventory-query-" + suffix;
        String staffName = "inventory-query-staff-" + suffix;
        String adminName = "inventory-query-admin-" + suffix;
        try {
            var managerInventory = queryService.inventory(
                    null,
                    PageRequest.of(0, 10, Sort.by("name")),
                    managerName
            );
            assertEquals(2, managerInventory.getTotalElements());
            assertEquals(branchId, managerInventory.getContent().get(0).branchId());

            var lowStock = queryService.lowStock(
                    null,
                    PageRequest.of(0, 10, Sort.by("name")),
                    staffName
            );
            assertEquals(1, lowStock.getTotalElements());
            assertEquals(lowStockId, lowStock.getContent().get(0).materialId());

            assertThrows(
                    ResponseStatusException.class,
                    () -> queryService.inventory(
                            otherBranchId,
                            org.springframework.data.domain.PageRequest.of(0, 10),
                            managerName
                    )
            );
            assertThrows(
                    ResponseStatusException.class,
                    () -> queryService.material(lowStockId, otherBranchId, staffName)
            );

            var allBranches = queryService.inventory(
                    null,
                    org.springframework.data.domain.PageRequest.of(0, 10),
                    adminName
            );
            var filteredAdminInventory = queryService.inventory(
                    branchId,
                    org.springframework.data.domain.PageRequest.of(0, 10),
                    adminName
            );
            var otherBranchInventory = queryService.inventory(
                    otherBranchId,
                    org.springframework.data.domain.PageRequest.of(0, 10),
                    adminName
            );
            assertEquals(2, filteredAdminInventory.getTotalElements());
            assertEquals(1, otherBranchInventory.getTotalElements());
            assertTrue(allBranches.getTotalElements() >= 3);

            var today = LocalDate.now();
            var firstPage = queryService.transactions(
                    branchId,
                    lowStockId,
                    InventoryTransactionType.STOCK_OUT,
                    today,
                    today,
                    org.springframework.data.domain.PageRequest.of(0, 1),
                    staffName
            );
            assertEquals(1, firstPage.getTotalElements());
            assertEquals(1, firstPage.getTotalPages());
            assertEquals(InventoryTransactionType.STOCK_OUT,
                    firstPage.getContent().get(0).transactionType());

            var pagedHistory = queryService.transactions(
                    branchId,
                    lowStockId,
                    null,
                    null,
                    null,
                    org.springframework.data.domain.PageRequest.of(0, 1),
                    managerName
            );
            assertEquals(2, pagedHistory.getTotalElements());
            assertEquals(2, pagedHistory.getTotalPages());
            assertEquals(InventoryTransactionType.ADJUSTMENT,
                    pagedHistory.getContent().get(0).transactionType());

            assertThrows(
                    ResponseStatusException.class,
                    () -> queryService.material(otherMaterialId, null, staffName)
            );
        } finally {
            jdbcTemplate.update(
                    "DELETE FROM inventory_transactions WHERE branch_id IN (?, ?)",
                    branchId,
                    otherBranchId
            );
            jdbcTemplate.update(
                    "DELETE FROM materials WHERE branch_id IN (?, ?)",
                    branchId,
                    otherBranchId
            );
            jdbcTemplate.update(
                    "DELETE FROM users WHERE id IN (?, ?, ?)",
                    managerId,
                    staffId,
                    adminId
            );
            jdbcTemplate.update("DELETE FROM branches WHERE id IN (?, ?)", branchId, otherBranchId);
        }
    }

    private Long insertMaterial(
            String name,
            Long branchId,
            Long userId,
            BigDecimal stock,
            BigDecimal reorderLevel
    ) {
        return insert(
                "INSERT INTO materials "
                        + "(name, brand, specification, unit, price, stock, reorder_level, "
                        + "branch_id, created_by, updated_by) "
                        + "VALUES (?, 'Test brand', 'Test specification', 'unit', ?, ?, ?, ?, ?, ?)",
                name,
                new BigDecimal("1.00"),
                stock,
                reorderLevel,
                branchId,
                userId,
                userId
        );
    }

    private void insertTransaction(
            Long branchId,
            Long materialId,
            Long userId,
            String type,
            String referenceType,
            Long referenceId
    ) {
        jdbcTemplate.update(
                "INSERT INTO inventory_transactions "
                        + "(branch_id, material_id, transaction_type, quantity, previous_stock, "
                        + "new_stock, reference_type, reference_id, reason, created_by) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                branchId,
                materialId,
                type,
                new BigDecimal("1.000"),
                new BigDecimal("3.000"),
                new BigDecimal("2.000"),
                referenceType,
                referenceId,
                "ADJUSTMENT".equals(type) ? "Count correction" : null,
                userId
        );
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
}
