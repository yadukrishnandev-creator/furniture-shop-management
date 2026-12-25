package com.furnitureshop.purchase;

import com.furnitureshop.inventory.InventoryReferenceType;
import com.furnitureshop.inventory.InventoryTransactionRepository;
import com.furnitureshop.inventory.InventoryTransactionType;
import com.furnitureshop.material.CreateMaterialRequest;
import com.furnitureshop.material.MaterialResponse;
import com.furnitureshop.material.MaterialService;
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
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
class PurchaseReceiptInventoryIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PurchaseReceiptService receiptService;

    @Autowired
    private MaterialService materialService;

    @Autowired
    private PurchaseService purchaseService;

    @MockitoSpyBean
    private InventoryTransactionRepository inventoryTransactionRepository;

    @MockitoSpyBean
    private PurchaseReceiptItemRepository receiptItemRepository;

    @Test
    void confirmedReceiptCreatesStockInUsingActualReceivedQuantity() {
        Fixture fixture = createFixture();
        try {
            PurchaseReceiptResponse receipt = receive(fixture, key(fixture), "3.250");

            assertEquals(new BigDecimal("3.250"), stock(fixture));
            assertEquals(PurchaseStatus.PARTIALLY_RECEIVED,
                    purchaseStatus(fixture));
            assertEquals(new BigDecimal("3.250"), itemReceived(fixture));
            assertMovement(
                    receipt.id(),
                    fixture,
                    new BigDecimal("3.250"),
                    new BigDecimal("0.000"),
                    new BigDecimal("3.250")
            );
        } finally {
            cleanup(fixture);
        }
    }

    @Test
    void creatingMaterialPurchaseAndPurchaseItemDoesNotChangeStock() {
        Fixture fixture = createFixture();
        Long createdMaterialId = null;
        Long createdPurchaseId = null;
        try {
            MaterialResponse material = materialService.createMaterial(
                    new CreateMaterialRequest(
                            "New material " + fixture.suffix(),
                            "Test brand",
                            "Test specification",
                            "unit",
                            new BigDecimal("2.00"),
                            fixture.branchId()
                    ),
                    fixture.username()
            );
            createdMaterialId = material.id();
            assertEquals(BigDecimal.ZERO, material.stock());
            assertEquals(BigDecimal.ZERO.setScale(3), stock(fixture, createdMaterialId));
            assertEquals(0, countTransactions(fixture.branchId(), createdMaterialId));

            PurchaseResponse purchase = purchaseService.create(
                    new CreatePurchaseRequest(
                            fixture.branchId(),
                            fixture.supplierId(),
                            null,
                            null
                    ),
                    fixture.username()
            );
            createdPurchaseId = purchase.id();
            assertEquals(BigDecimal.ZERO.setScale(3), stock(fixture, createdMaterialId));
            assertEquals(0, countTransactions(fixture.branchId(), createdMaterialId));

            purchaseService.addItem(
                    purchase.id(),
                    new AddPurchaseItemRequest(
                            createdMaterialId,
                            new BigDecimal("5.000"),
                            new BigDecimal("1.00")
                    ),
                    fixture.username()
            );

            assertEquals(BigDecimal.ZERO.setScale(3), stock(fixture, createdMaterialId));
            assertEquals(0, countTransactions(fixture.branchId(), createdMaterialId));
        } finally {
            if (createdPurchaseId != null) {
                jdbcTemplate.update(
                        "DELETE FROM purchase_items WHERE purchase_id = ?",
                        createdPurchaseId
                );
                jdbcTemplate.update(
                        "DELETE FROM purchases WHERE id = ?",
                        createdPurchaseId
                );
            }
            if (createdMaterialId != null) {
                jdbcTemplate.update(
                        "DELETE FROM materials WHERE id = ? AND branch_id = ?",
                        createdMaterialId,
                        fixture.branchId()
                );
            }
            cleanup(fixture);
        }
    }

    @Test
    void replayReturnsExistingReceiptWithoutIncreasingStockAgain() {
        Fixture fixture = createFixture();
        try {
            String key = key(fixture);
            PurchaseReceiptResponse initial = receive(fixture, key, "3.000");
            PurchaseReceiptResponse replay = receive(fixture, key, "3.000");

            assertEquals(initial.id(), replay.id());
            assertEquals(new BigDecimal("3.000"), stock(fixture));
            assertEquals(1, countTransactions(fixture));
            assertEquals(1, countReceipts(fixture));
        } finally {
            cleanup(fixture);
        }
    }

    @Test
    void sameIdempotencyKeyWithDifferentRequestConflicts() {
        Fixture fixture = createFixture();
        try {
            String key = key(fixture);
            receive(fixture, key, "3.000");

            assertThrows(
                    ResponseStatusException.class,
                    () -> receive(fixture, key, "4.000")
            );

            assertEquals(new BigDecimal("3.000"), stock(fixture));
            assertEquals(1, countTransactions(fixture));
        } finally {
            cleanup(fixture);
        }
    }

    @Test
    void partialReceiptsUseSeparateReferencesAndCumulativePurchaseStatus() {
        Fixture fixture = createFixture();
        try {
            PurchaseReceiptResponse first = receive(fixture, key(fixture), "4.000");
            PurchaseReceiptResponse second = receive(fixture, key(fixture), "6.000");

            assertNotEquals(first.id(), second.id());
            assertEquals(new BigDecimal("10.000"), stock(fixture));
            assertEquals(new BigDecimal("10.000"), itemReceived(fixture));
            assertEquals(PurchaseStatus.RECEIVED, purchaseStatus(fixture));
            assertMovement(
                    first.id(),
                    fixture,
                    new BigDecimal("4.000"),
                    new BigDecimal("0.000"),
                    new BigDecimal("4.000")
            );
            assertMovement(
                    second.id(),
                    fixture,
                    new BigDecimal("6.000"),
                    new BigDecimal("4.000"),
                    new BigDecimal("10.000")
            );
            assertEquals(2, countTransactions(fixture));
            assertEquals(2, countReceipts(fixture));
        } finally {
            cleanup(fixture);
        }
    }

    @Test
    void concurrentReplayOfSameReceiptCreatesOneReceiptAndOneMovement()
            throws Exception {
        Fixture fixture = createFixture();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            String key = key(fixture);
            CountDownLatch start = new CountDownLatch(1);
            Future<PurchaseReceiptResponse> first = executor.submit(() -> {
                start.await();
                return receive(fixture, key, "2.000");
            });
            Future<PurchaseReceiptResponse> second = executor.submit(() -> {
                start.await();
                return receive(fixture, key, "2.000");
            });
            start.countDown();

            PurchaseReceiptResponse firstResult = first.get();
            PurchaseReceiptResponse secondResult = second.get();
            assertEquals(firstResult.id(), secondResult.id());
            assertEquals(new BigDecimal("2.000"), stock(fixture));
            assertEquals(1, countReceipts(fixture));
            assertEquals(1, countTransactions(fixture));
        } finally {
            executor.shutdownNow();
            cleanup(fixture);
        }
    }

    @Test
    void auditInsertFailureRollsBackReceiptItemsStatusAndStock() {
        Fixture fixture = createFixture();
        try {
            doThrow(new DataIntegrityViolationException("simulated audit failure"))
                    .when(inventoryTransactionRepository)
                    .saveAndFlush(any());

            assertThrows(
                    ResponseStatusException.class,
                    () -> receive(fixture, key(fixture), "2.000")
            );

            assertRolledBack(fixture);
        } finally {
            cleanup(fixture);
        }
    }

    @Test
    void receiptItemPersistenceFailureRollsBackReceiptAndStock() {
        Fixture fixture = createFixture();
        try {
            doThrow(new DataIntegrityViolationException(
                    "simulated receipt item failure"
            )).when(receiptItemRepository).save(any(PurchaseReceiptItem.class));

            assertThrows(
                    DataIntegrityViolationException.class,
                    () -> receive(fixture, key(fixture), "2.000")
            );

            assertRolledBack(fixture);
        } finally {
            cleanup(fixture);
        }
    }

    @Test
    void crossBranchReceiptRemainsRejected() {
        Fixture fixture = createFixture();
        Fixture otherBranch = createFixture();
        try {
            ResponseStatusException exception = assertThrows(
                    ResponseStatusException.class,
                    () -> receiptService.receive(
                            fixture.purchaseId(),
                            request(fixture, key(fixture), "2.000"),
                            otherBranch.username()
                    )
            );

            assertEquals(404, exception.getStatusCode().value());
            assertEquals(BigDecimal.ZERO.setScale(3), stock(fixture));
            assertEquals(0, countReceipts(fixture));
            assertEquals(0, countTransactions(fixture));
        } finally {
            cleanup(fixture);
            cleanup(otherBranch);
        }
    }

    private PurchaseReceiptResponse receive(
            Fixture fixture,
            String idempotencyKey,
            String quantity
    ) {
        return receiptService.receive(
                fixture.purchaseId(),
                request(fixture, idempotencyKey, quantity),
                fixture.username()
        );
    }

    private ReceivePurchaseRequest request(
            Fixture fixture,
            String idempotencyKey,
            String quantity
    ) {
        return new ReceivePurchaseRequest(
                idempotencyKey,
                null,
                List.of(new ReceivePurchaseItemRequest(
                        fixture.purchaseItemId(),
                        new BigDecimal(quantity)
                ))
        );
    }

    private Fixture createFixture() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Long branchId = insert(
                "INSERT INTO branches (code, name, address) VALUES (?, ?, ?)",
                "R" + suffix.substring(0, 7),
                "Receipt test " + suffix,
                "Test address"
        );
        String username = "receipt-test-" + suffix;
        Long userId = insert(
                "INSERT INTO users (username, password_hash, role, branch_id, active) "
                        + "VALUES (?, ?, 'BRANCH_MANAGER', ?, TRUE)",
                username,
                "unused",
                branchId
        );
        Long supplierId = insert(
                "INSERT INTO suppliers "
                        + "(name, contact_person, phone, address, branch_id, "
                        + "created_by, updated_by) VALUES (?, ?, ?, ?, ?, ?, ?)",
                "Supplier " + suffix,
                "Test Contact",
                suffix.substring(0, 10),
                "Supplier address",
                branchId,
                userId,
                userId
        );
        Long materialId = insert(
                "INSERT INTO materials "
                        + "(name, brand, specification, unit, price, stock, branch_id, "
                        + "created_by, updated_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "Material " + suffix,
                "Test brand",
                "Test specification",
                "unit",
                new BigDecimal("1.00"),
                BigDecimal.ZERO.setScale(3),
                branchId,
                userId,
                userId
        );
        Long purchaseId = insert(
                "INSERT INTO purchases "
                        + "(branch_id, supplier_id, status, created_by, updated_by) "
                        + "VALUES (?, ?, 'ORDERED', ?, ?)",
                branchId,
                supplierId,
                userId,
                userId
        );
        Long purchaseItemId = insert(
                "INSERT INTO purchase_items "
                        + "(purchase_id, branch_id, material_id, quantity_ordered, "
                        + "quantity_received, unit_cost) VALUES (?, ?, ?, ?, 0, ?)",
                purchaseId,
                branchId,
                materialId,
                new BigDecimal("10.000"),
                new BigDecimal("1.00")
        );
        return new Fixture(
                branchId,
                userId,
                supplierId,
                materialId,
                purchaseId,
                purchaseItemId,
                username,
                suffix
        );
    }

    private void assertMovement(
            Long receiptId,
            Fixture fixture,
            BigDecimal quantity,
            BigDecimal previousStock,
            BigDecimal newStock
    ) {
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM inventory_transactions "
                        + "WHERE branch_id = ? AND material_id = ? "
                        + "AND transaction_type = ? AND reference_type = ? "
                        + "AND reference_id = ? AND quantity = ? "
                        + "AND previous_stock = ? AND new_stock = ?",
                Integer.class,
                fixture.branchId(),
                fixture.materialId(),
                InventoryTransactionType.STOCK_IN.name(),
                InventoryReferenceType.PURCHASE_RECEIPT.name(),
                receiptId,
                quantity,
                previousStock,
                newStock
        ));
    }

    private void assertRolledBack(Fixture fixture) {
        assertEquals(BigDecimal.ZERO.setScale(3), stock(fixture));
        assertEquals(0, countReceipts(fixture));
        assertEquals(0, countReceiptItems(fixture));
        assertEquals(0, countTransactions(fixture));
        assertEquals(BigDecimal.ZERO.setScale(3), itemReceived(fixture));
        assertEquals(PurchaseStatus.ORDERED, purchaseStatus(fixture));
    }

    private BigDecimal stock(Fixture fixture) {
        return stock(fixture, fixture.materialId());
    }

    private BigDecimal stock(Fixture fixture, Long materialId) {
        return jdbcTemplate.queryForObject(
                "SELECT stock FROM materials WHERE id = ? AND branch_id = ?",
                BigDecimal.class,
                materialId,
                fixture.branchId()
        );
    }

    private BigDecimal itemReceived(Fixture fixture) {
        return jdbcTemplate.queryForObject(
                "SELECT quantity_received FROM purchase_items WHERE id = ?",
                BigDecimal.class,
                fixture.purchaseItemId()
        );
    }

    private PurchaseStatus purchaseStatus(Fixture fixture) {
        return PurchaseStatus.valueOf(jdbcTemplate.queryForObject(
                "SELECT status FROM purchases WHERE id = ?",
                String.class,
                fixture.purchaseId()
        ));
    }

    private int countTransactions(Fixture fixture) {
        return countTransactions(fixture.branchId(), fixture.materialId());
    }

    private int countTransactions(Long branchId, Long materialId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM inventory_transactions "
                        + "WHERE branch_id = ? AND material_id = ?",
                Integer.class,
                branchId,
                materialId
        );
    }

    private int countReceipts(Fixture fixture) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM purchase_receipts WHERE purchase_id = ?",
                Integer.class,
                fixture.purchaseId()
        );
    }

    private int countReceiptItems(Fixture fixture) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM purchase_receipt_items WHERE purchase_id = ?",
                Integer.class,
                fixture.purchaseId()
        );
    }

    private void cleanup(Fixture fixture) {
        jdbcTemplate.update(
                "DELETE FROM inventory_transactions WHERE branch_id = ? AND material_id = ?",
                fixture.branchId(),
                fixture.materialId()
        );
        jdbcTemplate.update(
                "DELETE FROM purchase_receipt_items WHERE purchase_id = ?",
                fixture.purchaseId()
        );
        jdbcTemplate.update(
                "DELETE FROM purchase_receipts WHERE purchase_id = ?",
                fixture.purchaseId()
        );
        jdbcTemplate.update(
                "DELETE FROM purchase_items WHERE purchase_id = ?",
                fixture.purchaseId()
        );
        jdbcTemplate.update("DELETE FROM purchases WHERE id = ?", fixture.purchaseId());
        jdbcTemplate.update(
                "DELETE FROM materials WHERE id = ? AND branch_id = ?",
                fixture.materialId(),
                fixture.branchId()
        );
        jdbcTemplate.update("DELETE FROM suppliers WHERE id = ?", fixture.supplierId());
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", fixture.userId());
        jdbcTemplate.update("DELETE FROM branches WHERE id = ?", fixture.branchId());
    }

    private String key(Fixture fixture) {
        return "receipt-key-" + fixture.suffix() + "-" + UUID.randomUUID();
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
            Long userId,
            Long supplierId,
            Long materialId,
            Long purchaseId,
            Long purchaseItemId,
            String username,
            String suffix
    ) {
    }
}
