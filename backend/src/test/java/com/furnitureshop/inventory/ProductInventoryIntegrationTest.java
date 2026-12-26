package com.furnitureshop.inventory;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
class ProductInventoryIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private ProductInventoryQueryService queryService;

    @MockitoSpyBean
    private ProductInventoryTransactionRepository transactionRepository;

    @Test
    void stockMovementsPersistAuditAndDatabaseGeneratedTimestampAndReplayIdempotently() {
        Fixture fixture = createFixture(0L);
        try {
            ProductInventoryTransaction movement = inventoryService.productStockIn(
                    fixture.branchId(),
                    fixture.productId(),
                    4L,
                    ProductInventoryReferenceType.MANUAL_RECEIPT,
                    7001L,
                    fixture.username()
            );
            assertNotNull(movement.getCreatedAt());
            assertEquals(4L, movement.getNewStock());

            ProductInventoryTransaction replay = inventoryService.productStockIn(
                    fixture.branchId(),
                    fixture.productId(),
                    4L,
                    ProductInventoryReferenceType.MANUAL_RECEIPT,
                    7001L,
                    fixture.username()
            );
            assertEquals(movement.getId(), replay.getId());
            assertEquals(4L, persistedQuantity(fixture));
            assertEquals(1, persistedMovementCount(fixture));

            ProductInventoryMovementResponse stockOut =
                    ProductInventoryMovementResponse.from(inventoryService.productStockOut(
                            fixture.branchId(),
                            fixture.productId(),
                            1L,
                            ProductInventoryReferenceType.MANUAL_ISSUE,
                            7002L,
                            fixture.username()
                    ));
            assertNotNull(stockOut.createdAt());
            var history = queryService.transactions(
                    fixture.branchId(),
                    fixture.productId(),
                    null,
                    LocalDate.now().minusDays(1),
                    LocalDate.now().plusDays(1),
                    org.springframework.data.domain.PageRequest.of(0, 10),
                    fixture.username()
            );
            assertEquals(2, history.getTotalElements());
            var stockInHistory = history.getContent().stream()
                    .filter(item -> item.id().equals(movement.getId()))
                    .findFirst()
                    .orElseThrow();
            assertEquals(movement.getCreatedAt(), stockInHistory.createdAt());
            assertNotNull(jdbcTemplate.queryForObject(
                    "SELECT created_at FROM product_inventory_transactions WHERE id = ?",
                    java.time.LocalDateTime.class,
                    movement.getId()
            ));
        } finally {
            deleteFixture(fixture);
        }
    }

    @Test
    void auditInsertFailureRollsBackProductQuantity() {
        Fixture fixture = createFixture(5L);
        try {
            doThrow(new DataIntegrityViolationException("simulated audit insert failure"))
                    .when(transactionRepository)
                    .saveAndFlush(any(ProductInventoryTransaction.class));

            assertThrows(
                    ResponseStatusException.class,
                    () -> inventoryService.productStockOut(
                            fixture.branchId(),
                            fixture.productId(),
                            2L,
                            ProductInventoryReferenceType.MANUAL_ISSUE,
                            7101L,
                            fixture.username()
                    )
            );
            assertEquals(5L, persistedQuantity(fixture));
            assertEquals(0, persistedMovementCount(fixture));
        } finally {
            deleteFixture(fixture);
        }
    }

    @Test
    void pessimisticLockPreventsConcurrentOverselling() throws Exception {
        Fixture fixture = createFixture(1L);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Boolean> first = executor.submit(() -> attemptStockOut(
                    start,
                    fixture,
                    7201L
            ));
            Future<Boolean> second = executor.submit(() -> attemptStockOut(
                    start,
                    fixture,
                    7202L
            ));
            start.countDown();

            boolean firstSucceeded = first.get();
            boolean secondSucceeded = second.get();
            assertTrue(firstSucceeded ^ secondSucceeded);
            assertEquals(0L, persistedQuantity(fixture));
            assertEquals(1, persistedMovementCount(fixture));
        } finally {
            executor.shutdownNow();
            deleteFixture(fixture);
        }
    }

    private boolean attemptStockOut(
            CountDownLatch start,
            Fixture fixture,
            long referenceId
    ) throws InterruptedException {
        start.await();
        try {
            inventoryService.productStockOut(
                    fixture.branchId(),
                    fixture.productId(),
                    1L,
                    ProductInventoryReferenceType.MANUAL_ISSUE,
                    referenceId,
                    fixture.username()
            );
            return true;
        } catch (ResponseStatusException exception) {
            return false;
        }
    }

    private Fixture createFixture(long quantity) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Long branchId = insert(
                "INSERT INTO branches (code, name, address) VALUES (?, ?, ?)",
                "PI" + suffix.substring(0, 6),
                "Product inventory " + suffix,
                "Test address"
        );
        String username = "product-inventory-" + suffix;
        Long userId = insert(
                "INSERT INTO users (username, password_hash, role, branch_id, active) "
                        + "VALUES (?, ?, 'BRANCH_MANAGER', ?, TRUE)",
                username,
                "unused",
                branchId
        );
        Long productId = insert(
                "INSERT INTO products "
                        + "(sku, name, category, description, cost_price, selling_price, "
                        + "created_by, updated_by) VALUES (?, ?, 'LIVING_ROOM', ?, ?, ?, ?, ?)",
                "PI-" + suffix,
                "Integration sofa " + suffix,
                "Test product",
                new BigDecimal("10.00"),
                new BigDecimal("20.00"),
                userId,
                userId
        );
        jdbcTemplate.update(
                "INSERT INTO product_branch_inventory (branch_id, product_id, quantity) "
                        + "VALUES (?, ?, ?)",
                branchId,
                productId,
                quantity
        );
        return new Fixture(branchId, productId, userId, username);
    }

    private void deleteFixture(Fixture fixture) {
        jdbcTemplate.update(
                "DELETE FROM product_inventory_transactions WHERE branch_id = ? AND product_id = ?",
                fixture.branchId(),
                fixture.productId()
        );
        jdbcTemplate.update(
                "DELETE FROM product_branch_inventory WHERE branch_id = ? AND product_id = ?",
                fixture.branchId(),
                fixture.productId()
        );
        jdbcTemplate.update("DELETE FROM products WHERE id = ?", fixture.productId());
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", fixture.userId());
        jdbcTemplate.update("DELETE FROM branches WHERE id = ?", fixture.branchId());
    }

    private long persistedQuantity(Fixture fixture) {
        return jdbcTemplate.queryForObject(
                "SELECT quantity FROM product_branch_inventory "
                        + "WHERE branch_id = ? AND product_id = ?",
                Long.class,
                fixture.branchId(),
                fixture.productId()
        );
    }

    private int persistedMovementCount(Fixture fixture) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM product_inventory_transactions "
                        + "WHERE branch_id = ? AND product_id = ?",
                Integer.class,
                fixture.branchId(),
                fixture.productId()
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

    private record Fixture(
            Long branchId,
            Long productId,
            Long userId,
            String username
    ) {
    }
}
