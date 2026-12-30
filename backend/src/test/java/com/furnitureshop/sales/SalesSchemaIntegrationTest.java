package com.furnitureshop.sales;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.customer.Customer;
import com.furnitureshop.product.Product;
import com.furnitureshop.user.User;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.server.ResponseStatusException;

import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class SalesSchemaIntegrationTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Flyway flyway;

    @Autowired
    private SalesInvoiceSequenceRepository invoiceSequenceRepository;

    @Autowired
    private SalesOrderService salesOrderService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    @Transactional
    void flywayValidatesAndSalesEntitiesMapBranchScopedCustomerAndProductSnapshots() {
        flyway.validate();
        Fixture fixture = fixture();

        SalesOrder order = new SalesOrder(
                entityManager.getReference(Branch.class, fixture.branchId()),
                entityManager.getReference(Customer.class, fixture.customerId()),
                entityManager.getReference(User.class, fixture.userId()),
                "Order note"
        );
        entityManager.persist(order);
        entityManager.flush();

        SalesOrderItem item = new SalesOrderItem(
                order,
                entityManager.getReference(Product.class, fixture.productId()),
                "SKU-" + fixture.suffix(),
                "Snapshot chair",
                "DINING",
                "Solid timber dining chair",
                "Solid timber",
                "45 x 50 x 90 cm",
                "https://example.test/chair.png",
                2,
                0,
                new BigDecimal("125.00"),
                false,
                SalesDiscountType.NONE,
                BigDecimal.ZERO,
                new BigDecimal("250.00"),
                BigDecimal.ZERO,
                null,
                null,
                BigDecimal.ZERO,
                new BigDecimal("250.00"),
                BigDecimal.ZERO,
                new BigDecimal("250.00")
        );
        entityManager.persist(item);
        entityManager.flush();
        Long orderId = order.getId();
        Long itemId = item.getId();
        entityManager.clear();

        SalesOrder persistedOrder = entityManager.find(SalesOrder.class, orderId);
        SalesOrderItem persistedItem = entityManager.find(SalesOrderItem.class, itemId);
        assertEquals(SalesOrderStatus.DRAFT, persistedOrder.getStatus());
        assertEquals("INR", persistedOrder.getCurrency());
        assertEquals(fixture.branchId(), persistedOrder.getBranchId());
        assertEquals(fixture.customerId(), persistedOrder.getCustomerId());
        assertEquals(fixture.customerId(), persistedOrder.getCustomer().getId());
        assertEquals(fixture.branchId(), persistedOrder.getCustomer().getBranch().getId());
        assertEquals(fixture.productId(), persistedItem.getProduct().getId());
        assertEquals("Snapshot chair", persistedItem.getProductNameSnapshot());
        assertEquals("Solid timber dining chair", persistedItem.getProductDescriptionSnapshot());
        assertEquals("https://example.test/chair.png", persistedItem.getProductImageUrlSnapshot());
        assertEquals(2L, persistedItem.getQuantityOrdered());
    }

    @Test
    @Transactional
    void salesOrderDraftCreationAndItemCalculationsUseServerProductAndGstValues() {
        Fixture fixture = fixture();
        String username = "sales-admin-" + fixture.suffix();
        String gstCode = "GST-ORDER-" + fixture.suffix();
        assignProductToBranch(fixture.branchId(), fixture.productId());
        insertGstConfiguration(
                fixture.userId(),
                gstCode,
                new BigDecimal("18.00"),
                LocalDate.of(2026, 1, 1),
                null,
                true
        );

        SalesOrderResponse created = salesOrderService.create(
                new CreateSalesOrderRequest(fixture.branchId(), fixture.customerId(), "  test order  "),
                username
        );
        assertEquals(SalesOrderStatus.DRAFT, created.status());
        assertEquals("test order", created.notes());
        assertEquals(
                0,
                created.grandTotal().compareTo(new BigDecimal("0.00"))
        );
        assertTrue(created.items().isEmpty());

        SalesOrderResponse withItem = salesOrderService.addItem(
                created.id(),
                new AddSalesOrderItemRequest(
                        fixture.productId(),
                        2L,
                        null,
                        SalesDiscountType.PERCENTAGE,
                        new BigDecimal("10.00"),
                        gstCode
                ),
                username
        );

        SalesOrderItemResponse item = withItem.items().get(0);
        assertEquals(new BigDecimal("250.00"), item.unitPrice());
        assertFalse(item.priceOverridden());
        assertEquals(new BigDecimal("500.00"), item.grossAmount());
        assertEquals(new BigDecimal("50.00"), item.discountAmount());
        assertEquals(new BigDecimal("18.00"), item.gstRate());
        assertEquals(new BigDecimal("450.00"), item.taxableAmount());
        assertEquals(new BigDecimal("81.00"), item.taxAmount());
        assertEquals(new BigDecimal("531.00"), item.lineTotal());
        assertEquals(new BigDecimal("500.00"), withItem.subtotal());
        assertEquals(new BigDecimal("50.00"), withItem.discountTotal());
        assertEquals(new BigDecimal("81.00"), withItem.taxTotal());
        assertEquals(new BigDecimal("531.00"), withItem.grandTotal());
        assertEquals("SKU-" + fixture.suffix(), item.productSku());

        assertEquals(0L, jdbcTemplate.queryForObject(
                "SELECT quantity FROM product_branch_inventory "
                        + "WHERE branch_id = ? AND product_id = ?",
                Long.class,
                fixture.branchId(),
                fixture.productId()
        ));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM product_inventory_transactions WHERE product_id = ?",
                Integer.class,
                fixture.productId()
        ));
        assertEquals(1, salesOrderService.list(
                fixture.branchId(),
                SalesOrderStatus.DRAFT,
                fixture.customerId(),
                LocalDate.now(),
                LocalDate.now(),
                PageRequest.of(0, 10),
                username
        ).getTotalElements());
    }

    @Test
    @Transactional
    void salesOrderEditsEnforceVersionsDiscountRulesAndAdminOnlyPriceOverrides() {
        Fixture fixture = fixture();
        String adminUsername = "sales-admin-" + fixture.suffix();
        String gstCode = "GST-EDIT-" + fixture.suffix();
        assignProductToBranch(fixture.branchId(), fixture.productId());
        insertGstConfiguration(
                fixture.userId(),
                gstCode,
                new BigDecimal("5.00"),
                LocalDate.of(2026, 1, 1),
                null,
                true
        );
        SalesOrderResponse order = salesOrderService.create(
                new CreateSalesOrderRequest(fixture.branchId(), fixture.customerId(), null),
                adminUsername
        );
        SalesOrderResponse added = salesOrderService.addItem(
                order.id(),
                new AddSalesOrderItemRequest(
                        fixture.productId(),
                        2L,
                        new BigDecimal("200.00"),
                        SalesDiscountType.FIXED,
                        new BigDecimal("25.00"),
                        gstCode
                ),
                adminUsername
        );
        SalesOrderItemResponse item = added.items().get(0);
        assertTrue(item.priceOverridden());
        assertEquals(new BigDecimal("200.00"), item.unitPrice());

        assertThrows(ResponseStatusException.class, () -> salesOrderService.updateItem(
                order.id(),
                item.id(),
                new UpdateSalesOrderItemRequest(
                        fixture.productId(),
                        2L,
                        null,
                        SalesDiscountType.FIXED,
                        new BigDecimal("500.01"),
                        gstCode,
                        item.version()
                ),
                adminUsername
        ));

        SalesOrderResponse updated = salesOrderService.updateItem(
                order.id(),
                item.id(),
                new UpdateSalesOrderItemRequest(
                        fixture.productId(),
                        1L,
                        null,
                        SalesDiscountType.PERCENTAGE,
                        new BigDecimal("10.00"),
                        gstCode,
                        item.version()
                ),
                adminUsername
        );
        SalesOrderItemResponse updatedItem = updated.items().get(0);
        assertEquals(new BigDecimal("250.00"), updatedItem.unitPrice());
        assertFalse(updatedItem.priceOverridden());
        assertEquals(new BigDecimal("25.00"), updatedItem.discountAmount());
        assertEquals(new BigDecimal("11.25"), updatedItem.taxAmount());
        assertEquals(new BigDecimal("236.25"), updated.grandTotal());
        assertThrows(ResponseStatusException.class, () -> salesOrderService.updateItem(
                order.id(),
                item.id(),
                new UpdateSalesOrderItemRequest(
                        fixture.productId(),
                        1L,
                        null,
                        SalesDiscountType.NONE,
                        BigDecimal.ZERO,
                        gstCode,
                        item.version()
                ),
                adminUsername
        ));

        SalesOrderResponse noItems = removeOrderItem(
                order.id(),
                updatedItem,
                adminUsername
        );
        assertTrue(noItems.items().isEmpty());
        assertEquals(BigDecimal.ZERO.setScale(2), noItems.grandTotal());
        assertThrows(ResponseStatusException.class, () -> salesOrderService.update(
                order.id(),
                new UpdateSalesOrderRequest("stale", order.version()),
                adminUsername
        ));
    }

    @Test
    @Transactional
    void salesOrderBranchAndCustomerAuthorizationIsEnforced() {
        Fixture fixture = fixture();
        Long otherBranchId = insert(
                "INSERT INTO branches (code, name, address) VALUES (?, ?, ?)",
                "X" + fixture.suffix().substring(0, 7),
                "Other branch",
                "Other address"
        );
        Long otherCustomerId = insert(
                "INSERT INTO customers "
                        + "(name, phone, address, branch_id, created_by, updated_by) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                "Other customer",
                "8" + fixture.suffix().substring(0, 9),
                "Other address",
                otherBranchId,
                fixture.userId(),
                fixture.userId()
        );
        assertThrows(ResponseStatusException.class, () -> salesOrderService.create(
                new CreateSalesOrderRequest(fixture.branchId(), otherCustomerId, null),
                "sales-admin-" + fixture.suffix()
        ));

        Long staffId = insert(
                "INSERT INTO users (username, password_hash, role, branch_id, active) "
                        + "VALUES (?, ?, 'STAFF', ?, TRUE)",
                "sales-staff-" + fixture.suffix(),
                "unused",
                fixture.branchId()
        );
        SalesOrderResponse order = salesOrderService.create(
                new CreateSalesOrderRequest(fixture.branchId(), fixture.customerId(), null),
                "sales-staff-" + fixture.suffix()
        );
        assertThrows(ResponseStatusException.class, () -> salesOrderService.get(
                order.id(),
                otherBranchId,
                "sales-staff-" + fixture.suffix()
        ));
        jdbcTemplate.update(
                "UPDATE customers SET active = FALSE WHERE id = ?",
                fixture.customerId()
        );
        assertThrows(ResponseStatusException.class, () -> salesOrderService.create(
                new CreateSalesOrderRequest(fixture.branchId(), fixture.customerId(), null),
                "sales-staff-" + fixture.suffix()
        ));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE id = ?",
                Integer.class,
                staffId
        ));
    }

    @Test
    @Transactional
    void onlyAdminMaySupplyManualSellingPriceOverride() {
        Fixture fixture = fixture();
        String gstCode = "GST-ROLE-" + fixture.suffix();
        String staffUsername = "sales-staff-price-" + fixture.suffix();
        assignProductToBranch(fixture.branchId(), fixture.productId());
        insertGstConfiguration(
                fixture.userId(),
                gstCode,
                new BigDecimal("18.00"),
                LocalDate.of(2026, 1, 1),
                null,
                true
        );
        insert(
                "INSERT INTO users (username, password_hash, role, branch_id, active) "
                        + "VALUES (?, ?, 'STAFF', ?, TRUE)",
                staffUsername,
                "unused",
                fixture.branchId()
        );
        SalesOrderResponse order = salesOrderService.create(
                new CreateSalesOrderRequest(fixture.branchId(), fixture.customerId(), null),
                staffUsername
        );

        ResponseStatusException forbidden = assertThrows(
                ResponseStatusException.class,
                () -> salesOrderService.addItem(
                        order.id(),
                        new AddSalesOrderItemRequest(
                                fixture.productId(),
                                1L,
                                new BigDecimal("200.00"),
                                SalesDiscountType.NONE,
                                BigDecimal.ZERO,
                                gstCode
                        ),
                        staffUsername
                )
        );
        assertEquals(403, forbidden.getStatusCode().value());
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sales_order_items WHERE sales_order_id = ?",
                Integer.class,
                order.id()
        ));
    }

    @Test
    @Transactional
    void confirmingDraftCreatesImmutableInvoiceFromOrderSnapshotsWithoutChangingInventory() {
        Fixture fixture = fixture();
        String username = "sales-admin-" + fixture.suffix();
        String gstCode = "GST-CONFIRM-" + fixture.suffix();
        assignProductToBranch(fixture.branchId(), fixture.productId());
        insertGstConfiguration(
                fixture.userId(),
                gstCode,
                new BigDecimal("18.00"),
                LocalDate.of(2026, 1, 1),
                null,
                true
        );
        SalesOrderResponse draft = salesOrderService.create(
                new CreateSalesOrderRequest(fixture.branchId(), fixture.customerId(), null),
                username
        );
        SalesOrderItemResponse draftItem = salesOrderService.addItem(
                draft.id(),
                new AddSalesOrderItemRequest(
                        fixture.productId(),
                        2L,
                        new BigDecimal("200.00"),
                        SalesDiscountType.FIXED,
                        new BigDecimal("25.00"),
                        gstCode
                ),
                username
        ).items().get(0);
        jdbcTemplate.update(
                "UPDATE products SET name = ?, description = ?, image_url = ?, selling_price = ? "
                        + "WHERE id = ?",
                "Renamed catalogue product",
                "Changed catalogue description",
                "https://example.test/current.png",
                new BigDecimal("999.00"),
                fixture.productId()
        );

        SalesInvoiceResponse invoice = salesOrderService.confirm(draft.id(), username);

        assertEquals("INV-S" + fixture.suffix().substring(0, 7) + "-"
                + invoice.fiscalPeriod() + "-000001", invoice.invoiceNumber());
        assertEquals(draft.id(), invoice.salesOrderId());
        assertEquals(new BigDecimal("400.00"), invoice.subtotal());
        assertEquals(new BigDecimal("25.00"), invoice.discountTotal());
        assertEquals(new BigDecimal("67.50"), invoice.taxTotal());
        assertEquals(new BigDecimal("442.50"), invoice.grandTotal());
        assertEquals(1, invoice.items().size());
        SalesInvoiceItemResponse invoiceItem = invoice.items().get(0);
        assertEquals(draftItem.id(), invoiceItem.salesOrderItemId());
        assertEquals(draftItem.productSku(), invoiceItem.productSku());
        assertEquals(draftItem.productName(), invoiceItem.productName());
        assertEquals(draftItem.productDescription(), invoiceItem.productDescription());
        assertEquals(draftItem.productImageUrl(), invoiceItem.productImageUrl());
        assertEquals(draftItem.unitPrice(), invoiceItem.unitPrice());
        assertEquals(draftItem.discountAmount(), invoiceItem.discountAmount());
        assertEquals(draftItem.gstRate(), invoiceItem.gstRate());
        assertEquals(draftItem.taxAmount(), invoiceItem.taxAmount());
        assertEquals(SalesOrderStatus.CONFIRMED,
                salesOrderService.get(draft.id(), fixture.branchId(), username).status());
        assertEquals(invoice.id(), salesOrderService
                .getInvoiceForOrder(draft.id(), fixture.branchId(), username).id());
        assertEquals(invoice.id(), salesOrderService
                .getInvoice(invoice.id(), fixture.branchId(), username).id());

        ResponseStatusException duplicateConfirmation = assertThrows(
                ResponseStatusException.class,
                () -> salesOrderService.confirm(draft.id(), username)
        );
        assertEquals(409, duplicateConfirmation.getStatusCode().value());
        assertEquals(0L, jdbcTemplate.queryForObject(
                "SELECT quantity FROM product_branch_inventory "
                        + "WHERE branch_id = ? AND product_id = ?",
                Long.class,
                fixture.branchId(),
                fixture.productId()
        ));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM product_inventory_transactions WHERE product_id = ?",
                Integer.class,
                fixture.productId()
        ));
    }

    @Test
    @Transactional
    void salesFulfilmentDeductsStockAndSupportsIdempotentReplay() {
        Fixture fixture = fixture();
        String username = "sales-admin-" + fixture.suffix();
        String gstCode = "GST-FULFIL-" + fixture.suffix();

        assignProductToBranch(fixture.branchId(), fixture.productId());
        insertGstConfiguration(
                fixture.userId(),
                gstCode,
                new BigDecimal("18.00"),
                LocalDate.of(2026, 1, 1),
                null,
                true
        );

        // Establish opening stock for this integration test.
        jdbcTemplate.update("""
                UPDATE product_branch_inventory
                SET quantity = ?
                WHERE branch_id = ? AND product_id = ?
                """,
                10L,
                fixture.branchId(),
                fixture.productId()
        );

        SalesOrderResponse draft = salesOrderService.create(
                new CreateSalesOrderRequest(
                        fixture.branchId(),
                        fixture.customerId(),
                        "Fulfilment integration test"
                ),
                username
        );

        SalesOrderItemResponse orderItem = salesOrderService.addItem(
                draft.id(),
                new AddSalesOrderItemRequest(
                        fixture.productId(),
                        2L,
                        null,
                        SalesDiscountType.NONE,
                        BigDecimal.ZERO,
                        gstCode
                ),
                username
        ).items().get(0);

        // Confirmation must not deduct stock.
        salesOrderService.confirm(draft.id(), username);
        assertEquals(
                10L,
                jdbcTemplate.queryForObject("""
                        SELECT quantity
                        FROM product_branch_inventory
                        WHERE branch_id = ? AND product_id = ?
                        """,
                        Long.class,
                        fixture.branchId(),
                        fixture.productId())
        );

        CreateSalesFulfilmentRequest firstRequest =
                new CreateSalesFulfilmentRequest(
                        List.of(new SalesFulfilmentLineRequest(orderItem.id(), 1L)),
                        "First partial dispatch"
                );
        String firstKey = "fulfil-first-" + fixture.suffix();

        SalesFulfilmentResponse firstFulfilment = salesOrderService.fulfil(
                draft.id(), firstRequest, firstKey, username
        );

        assertEquals(draft.id(), firstFulfilment.salesOrderId());
        assertEquals(1, firstFulfilment.items().size());
        assertEquals(orderItem.id(), firstFulfilment.items().get(0).salesOrderItemId());
        assertEquals(1L, firstFulfilment.items().get(0).quantity());
        assertEquals(
                9L,
                jdbcTemplate.queryForObject("""
                        SELECT quantity
                        FROM product_branch_inventory
                        WHERE branch_id = ? AND product_id = ?
                        """,
                        Long.class,
                        fixture.branchId(),
                        fixture.productId())
        );

        SalesOrderResponse partiallyFulfilled = salesOrderService.get(
                draft.id(), fixture.branchId(), username
        );
        assertEquals(SalesOrderStatus.PARTIALLY_FULFILLED, partiallyFulfilled.status());

        // Replaying the same key and payload must not deduct stock twice.
        SalesFulfilmentResponse replay = salesOrderService.fulfil(
                draft.id(), firstRequest, firstKey, username
        );
        assertEquals(firstFulfilment.id(), replay.id());
        assertEquals(
                9L,
                jdbcTemplate.queryForObject("""
                        SELECT quantity
                        FROM product_branch_inventory
                        WHERE branch_id = ? AND product_id = ?
                        """,
                        Long.class,
                        fixture.branchId(),
                        fixture.productId())
        );
        assertEquals(
                1,
                jdbcTemplate.queryForObject("""
                        SELECT COUNT(*)
                        FROM product_inventory_transactions
                        WHERE branch_id = ?
                          AND product_id = ?
                          AND reference_type = 'SALE'
                          AND reference_id = ?
                        """,
                        Integer.class,
                        fixture.branchId(),
                        fixture.productId(),
                        firstFulfilment.items().get(0).id())
        );

        CreateSalesFulfilmentRequest secondRequest =
                new CreateSalesFulfilmentRequest(
                        List.of(new SalesFulfilmentLineRequest(orderItem.id(), 1L)),
                        "Final dispatch"
                );
        SalesFulfilmentResponse secondFulfilment = salesOrderService.fulfil(
                draft.id(),
                secondRequest,
                "fulfil-second-" + fixture.suffix(),
                username
        );

        assertEquals(1, secondFulfilment.items().size());
        assertEquals(
                8L,
                jdbcTemplate.queryForObject("""
                        SELECT quantity
                        FROM product_branch_inventory
                        WHERE branch_id = ? AND product_id = ?
                        """,
                        Long.class,
                        fixture.branchId(),
                        fixture.productId())
        );

        SalesOrderResponse completedOrder = salesOrderService.get(
                draft.id(), fixture.branchId(), username
        );
        assertEquals(SalesOrderStatus.FULFILLED, completedOrder.status());
        assertEquals(
                2,
                jdbcTemplate.queryForObject("""
                        SELECT COUNT(*)
                        FROM product_inventory_transactions
                        WHERE branch_id = ?
                          AND product_id = ?
                          AND reference_type = 'SALE'
                        """,
                        Integer.class,
                        fixture.branchId(),
                        fixture.productId())
        );
    }

    @Test
    @Transactional
    void confirmationRejectsEmptyOrdersAndRevalidatesProductEligibility() {
        Fixture fixture = fixture();
        String username = "sales-admin-" + fixture.suffix();
        String gstCode = "GST-INVALID-" + fixture.suffix();
        assignProductToBranch(fixture.branchId(), fixture.productId());
        insertGstConfiguration(
                fixture.userId(),
                gstCode,
                new BigDecimal("5.00"),
                LocalDate.of(2026, 1, 1),
                null,
                true
        );
        SalesOrderResponse emptyOrder = salesOrderService.create(
                new CreateSalesOrderRequest(fixture.branchId(), fixture.customerId(), null),
                username
        );
        assertEquals(400, assertThrows(
                ResponseStatusException.class,
                () -> salesOrderService.confirm(emptyOrder.id(), username)
        ).getStatusCode().value());

        SalesOrderResponse order = salesOrderService.create(
                new CreateSalesOrderRequest(fixture.branchId(), fixture.customerId(), null),
                username
        );
        salesOrderService.addItem(
                order.id(),
                new AddSalesOrderItemRequest(
                        fixture.productId(),
                        1L,
                        null,
                        SalesDiscountType.NONE,
                        BigDecimal.ZERO,
                        gstCode
                ),
                username
        );
        jdbcTemplate.update(
                "UPDATE products SET active = FALSE WHERE id = ?",
                fixture.productId()
        );
        assertEquals(400, assertThrows(
                ResponseStatusException.class,
                () -> salesOrderService.confirm(order.id(), username)
        ).getStatusCode().value());
        assertEquals(SalesOrderStatus.DRAFT,
                salesOrderService.get(order.id(), fixture.branchId(), username).status());
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sales_invoices WHERE sales_order_id = ?",
                Integer.class,
                order.id()
        ));

        jdbcTemplate.update("UPDATE products SET active = TRUE WHERE id = ?", fixture.productId());
        SalesOrderResponse customerOrder = salesOrderService.create(
                new CreateSalesOrderRequest(fixture.branchId(), fixture.customerId(), null),
                username
        );
        salesOrderService.addItem(
                customerOrder.id(),
                new AddSalesOrderItemRequest(
                        fixture.productId(),
                        1L,
                        null,
                        SalesDiscountType.NONE,
                        BigDecimal.ZERO,
                        gstCode
                ),
                username
        );
        jdbcTemplate.update(
                "UPDATE customers SET active = FALSE WHERE id = ?",
                fixture.customerId()
        );
        assertEquals(400, assertThrows(
                ResponseStatusException.class,
                () -> salesOrderService.confirm(customerOrder.id(), username)
        ).getStatusCode().value());
        assertEquals(SalesOrderStatus.DRAFT,
                salesOrderService.get(customerOrder.id(), fixture.branchId(), username).status());
    }

    private SalesOrderResponse removeOrderItem(
            Long orderId,
            SalesOrderItemResponse item,
            String username
    ) {
        salesOrderService.removeItem(orderId, item.id(), item.version(), username);
        return salesOrderService.get(orderId, null, username);
    }

    private void assignProductToBranch(Long branchId, Long productId) {
        jdbcTemplate.update(
                "INSERT INTO product_branch_inventory (branch_id, product_id) VALUES (?, ?)",
                branchId,
                productId
        );
    }

    @Test
    @Transactional
    void gstConfigurationsRejectInvalidDatesAndOverlappingActiveRanges() {
        Fixture fixture = fixture();
        String code = "GST-" + fixture.suffix();
        Long firstId = insertGstConfiguration(
                fixture.userId(),
                code,
                new BigDecimal("18.00"),
                LocalDate.of(2026, 4, 1),
                LocalDate.of(2026, 7, 1),
                true
        );

        assertThrows(DataAccessException.class, () -> addGstConfiguration(
                fixture.userId(),
                code,
                new BigDecimal("12.00"),
                LocalDate.of(2026, 6, 30),
                null,
                true
        ));
        assertThrows(DataAccessException.class, () -> addGstConfiguration(
                fixture.userId(),
                code,
                new BigDecimal("12.00"),
                LocalDate.of(2026, 7, 1),
                LocalDate.of(2026, 7, 1),
                true
        ));

        Long adjacentId = insertGstConfiguration(
                fixture.userId(),
                code,
                new BigDecimal("12.00"),
                LocalDate.of(2026, 7, 1),
                null,
                true
        );
        assertEquals(2, activeConfigurationCount(code));

        updateGstConfiguration(
                firstId,
                code,
                new BigDecimal("17.00"),
                LocalDate.of(2026, 4, 1),
                LocalDate.of(2026, 7, 1),
                fixture.userId()
        );
        assertEquals(2, activeConfigurationCount(code));
        deleteGstConfiguration(adjacentId, code);
        assertEquals(1, activeConfigurationCount(code));
    }

    @Test
    void concurrentGstWritesCannotCreateOverlappingActiveRanges() throws Exception {
        GstFixture fixture = gstFixture();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Boolean> first = executor.submit(() -> insertGstAfterBarrier(
                    ready,
                    start,
                    fixture,
                    LocalDate.of(2027, 4, 1)
            ));
            Future<Boolean> second = executor.submit(() -> insertGstAfterBarrier(
                    ready,
                    start,
                    fixture,
                    LocalDate.of(2027, 5, 1)
            ));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            int successfulInserts = (first.get(10, TimeUnit.SECONDS) ? 1 : 0)
                    + (second.get(10, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, successfulInserts);
            assertEquals(1, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM gst_configurations "
                            + "WHERE gst_code = ? AND active = TRUE",
                    Integer.class,
                    fixture.code()
            ));
        } finally {
            start.countDown();
            executor.shutdownNow();
            deleteGstConfigurationsForCode(fixture.code());
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", fixture.userId());
            jdbcTemplate.update("DELETE FROM branches WHERE id = ?", fixture.branchId());
        }
    }

    @Test
    void gstProceduresUpdateActivateDeactivateAndDeleteConfigurations() {
        GstFixture fixture = gstFixture();
        String code = "GST-STATE-" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12);
        try {
            Long inactiveId = insertGstConfiguration(
                    fixture.userId(),
                    code,
                    new BigDecimal("5.00"),
                    LocalDate.of(2027, 1, 1),
                    LocalDate.of(2027, 2, 1),
                    false
            );
            assertEquals(0, activeConfigurationCount(code));

            updateGstConfiguration(
                    inactiveId,
                    code,
                    new BigDecimal("5.00"),
                    LocalDate.of(2027, 1, 1),
                    LocalDate.of(2027, 1, 20),
                    fixture.userId()
            );
            setGstConfigurationActive(inactiveId, code, true, fixture.userId());
            assertEquals(1, activeConfigurationCount(code));
            assertEquals(LocalDate.of(2027, 1, 20), configurationEffectiveTo(inactiveId));

            Long adjacentId = insertGstConfiguration(
                    fixture.userId(),
                    code,
                    new BigDecimal("12.00"),
                    LocalDate.of(2027, 2, 1),
                    null,
                    true
            );
            assertEquals(2, activeConfigurationCount(code));

            setGstConfigurationActive(inactiveId, code, false, fixture.userId());
            assertEquals(1, activeConfigurationCount(code));
            assertEquals(LocalDate.of(2027, 1, 20), configurationEffectiveTo(inactiveId));

            deleteGstConfiguration(adjacentId, code);
            assertEquals(0, activeConfigurationCount(code));
            assertEquals(1, codeLockCount(code));
        } finally {
            deleteGstConfigurationsForCode(code);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", fixture.userId());
            jdbcTemplate.update("DELETE FROM branches WHERE id = ?", fixture.branchId());
        }
    }

    @Test
    void gstProceduresRejectOverlapsAndCodeLockRowsAreProtected() {
        GstFixture fixture = gstFixture();
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String code = "GST-GUARD-" + suffix;
        try {
            insertGstConfiguration(
                    fixture.userId(),
                    code,
                    new BigDecimal("5.00"),
                    LocalDate.of(2027, 1, 1),
                    null,
                    true
            );

            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "DELETE FROM gst_configuration_code_locks WHERE gst_code = ?",
                    code
            ));
            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "UPDATE gst_configuration_code_locks SET gst_code = ? WHERE gst_code = ?",
                    "GST-OTHER-" + suffix,
                    code
            ));
            assertThrows(DataAccessException.class, () -> insertGstConfiguration(
                    fixture.userId(),
                    code,
                    new BigDecimal("12.00"),
                    LocalDate.of(2027, 1, 15),
                    null,
                    true
            ));
            assertEquals(1, activeConfigurationCount(code));
            assertEquals(1, codeLockCount(code));
        } finally {
            deleteGstConfigurationsForCode(code);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", fixture.userId());
            jdbcTemplate.update("DELETE FROM branches WHERE id = ?", fixture.branchId());
        }
    }

    @Test
    void gstProcedureCreationRollsBackConfigurationAndFirstLockRowTogether() {
        GstFixture fixture = gstFixture();
        String code = "GST-ROLLBACK-" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        try {
            transaction.execute(status -> {
                addGstConfiguration(
                        fixture.userId(),
                        code,
                        new BigDecimal("18.00"),
                        LocalDate.of(2027, 1, 1),
                        null,
                        true
                );
                status.setRollbackOnly();
                return null;
            });

            assertEquals(0, activeConfigurationCount(code));
            assertEquals(0, codeLockCount(code));
        } finally {
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", fixture.userId());
            jdbcTemplate.update("DELETE FROM branches WHERE id = ?", fixture.branchId());
        }
    }

    @Test
    void concurrentGstUpdatesValidIndividuallyCannotCreateAnOverlapTogether()
            throws Exception {
        GstFixture fixture = gstFixture();
        Long firstId = insertGstConfiguration(
                fixture.userId(),
                fixture.code(),
                new BigDecimal("5.00"),
                LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 1, 10),
                true
        );
        Long secondId = insertGstConfiguration(
                fixture.userId(),
                fixture.code(),
                new BigDecimal("12.00"),
                LocalDate.of(2027, 1, 30),
                LocalDate.of(2027, 2, 10),
                true
        );
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Boolean> first = executor.submit(() -> updateGstAfterBarrier(
                    ready,
                    start,
                    fixture.userId(),
                    firstId,
                    LocalDate.of(2027, 1, 10),
                    LocalDate.of(2027, 1, 25)
            ));
            Future<Boolean> second = executor.submit(() -> updateGstAfterBarrier(
                    ready,
                    start,
                    fixture.userId(),
                    secondId,
                    LocalDate.of(2027, 1, 20),
                    LocalDate.of(2027, 1, 30)
            ));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            int successfulUpdates = (first.get(10, TimeUnit.SECONDS) ? 1 : 0)
                    + (second.get(10, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, successfulUpdates);
            assertEquals(2, activeConfigurationCount(fixture.code()));
            assertFalse(activeGstRangesOverlap(fixture.code()));
        } finally {
            start.countDown();
            executor.shutdownNow();
            deleteGstConfigurationsForCode(fixture.code());
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", fixture.userId());
            jdbcTemplate.update("DELETE FROM branches WHERE id = ?", fixture.branchId());
        }
    }

    @Test
    void concurrentActivationAndInsertCannotCreateOverlappingActiveRanges()
            throws Exception {
        GstFixture fixture = gstFixture();
        Long inactiveId = insertGstConfiguration(
                fixture.userId(),
                fixture.code(),
                new BigDecimal("5.00"),
                LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 2, 1),
                false
        );
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Boolean> activation = executor.submit(() -> activateGstAfterBarrier(
                    ready,
                    start,
                    fixture.userId(),
                    inactiveId
            ));
            Future<Boolean> insertion = executor.submit(() -> insertGstAfterBarrier(
                    ready,
                    start,
                    fixture,
                    LocalDate.of(2027, 1, 15)
            ));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            int successfulWrites = (activation.get(10, TimeUnit.SECONDS) ? 1 : 0)
                    + (insertion.get(10, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, successfulWrites);
            assertEquals(1, activeConfigurationCount(fixture.code()));
            assertFalse(activeGstRangesOverlap(fixture.code()));
        } finally {
            start.countDown();
            executor.shutdownNow();
            deleteGstConfigurationsForCode(fixture.code());
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", fixture.userId());
            jdbcTemplate.update("DELETE FROM branches WHERE id = ?", fixture.branchId());
        }
    }

    @Test
    void invoiceSequenceInitialRowCreationIsSerializedAndThenPessimisticallyLocked()
            throws Exception {
        GstFixture fixture = gstFixture();
        SalesInvoiceSequenceId sequenceId = new SalesInvoiceSequenceId(
                fixture.branchId(),
                "2027-28"
        );
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<Long>> allocations = List.of(
                    executor.submit(() -> allocateAfterBarrier(ready, start, sequenceId)),
                    executor.submit(() -> allocateAfterBarrier(ready, start, sequenceId))
            );
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            List<Long> allocatedNumbers = allocations.stream()
                    .map(SalesSchemaIntegrationTest::getAllocation)
                    .sorted()
                    .toList();
            assertEquals(List.of(1L, 2L), allocatedNumbers);
            assertEquals(2L, invoiceSequenceRepository.findById(sequenceId)
                    .orElseThrow()
                    .getLastSequence());
        } finally {
            start.countDown();
            executor.shutdownNow();
            jdbcTemplate.update(
                    "DELETE FROM sales_invoice_sequences WHERE branch_id = ? AND fiscal_period = ?",
                    fixture.branchId(),
                    "2027-28"
            );
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", fixture.userId());
            jdbcTemplate.update("DELETE FROM branches WHERE id = ?", fixture.branchId());
        }
    }

    @Test
    @Transactional
    void compositeCustomerBranchKeyAndIdempotencyKeysAreEnforced() {
        Fixture fixture = fixture();
        Long otherBranchId = insert(
                "INSERT INTO branches (code, name, address) VALUES (?, ?, ?)",
                "B" + fixture.suffix().substring(0, 9),
                "Other " + fixture.suffix(),
                "Other test address"
        );

        assertThrows(DataAccessException.class, () -> insertOrder(
                otherBranchId,
                fixture.customerId(),
                fixture.userId()
        ));

        Long orderId = insertOrder(
                fixture.branchId(),
                fixture.customerId(),
                fixture.userId()
        );
        String key = "request-" + fixture.suffix();
        String hash = "a".repeat(64);
        jdbcTemplate.update(
                "INSERT INTO sales_fulfilments "
                        + "(sales_order_id, branch_id, idempotency_key, request_hash, fulfilled_by) "
                        + "VALUES (?, ?, ?, ?, ?)",
                orderId,
                fixture.branchId(),
                key,
                hash,
                fixture.userId()
        );
        assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                "INSERT INTO sales_fulfilments "
                        + "(sales_order_id, branch_id, idempotency_key, request_hash, fulfilled_by) "
                        + "VALUES (?, ?, ?, ?, ?)",
                orderId,
                fixture.branchId(),
                key,
                hash,
                fixture.userId()
        ));

        jdbcTemplate.update(
                "INSERT INTO sales_payments "
                        + "(sales_order_id, branch_id, amount, payment_method, idempotency_key, "
                        + "request_hash, created_by) VALUES (?, ?, ?, ?, ?, ?, ?)",
                orderId,
                fixture.branchId(),
                new BigDecimal("30.00"),
                SalesPaymentMethod.UPI.name(),
                key,
                hash,
                fixture.userId()
        );
        assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                "INSERT INTO sales_payments "
                        + "(sales_order_id, branch_id, amount, payment_method, idempotency_key, "
                        + "request_hash, created_by) VALUES (?, ?, ?, ?, ?, ?, ?)",
                orderId,
                fixture.branchId(),
                new BigDecimal("30.00"),
                SalesPaymentMethod.UPI.name(),
                key,
                hash,
                fixture.userId()
        ));
    }

    @Test
    @Transactional
    void issuedInvoiceSnapshotsCannotBeUpdatedOrDeleted() {
        Fixture fixture = fixture();
        SalesOrder order = new SalesOrder(
                entityManager.getReference(Branch.class, fixture.branchId()),
                entityManager.getReference(Customer.class, fixture.customerId()),
                entityManager.getReference(User.class, fixture.userId()),
                null
        );
        entityManager.persist(order);
        entityManager.flush();
        SalesOrderItem orderItem = new SalesOrderItem(
                order,
                entityManager.getReference(Product.class, fixture.productId()),
                "SKU-" + fixture.suffix(),
                "Order-time chair",
                "DINING",
                "Order-time description",
                "Oak",
                "45 x 50 x 90 cm",
                "https://example.test/order-chair.png",
                1,
                0,
                new BigDecimal("250.00"),
                false,
                SalesDiscountType.NONE,
                BigDecimal.ZERO,
                new BigDecimal("250.00"),
                BigDecimal.ZERO,
                null,
                null,
                BigDecimal.ZERO,
                new BigDecimal("250.00"),
                BigDecimal.ZERO,
                new BigDecimal("250.00")
        );
        entityManager.persist(orderItem);
        entityManager.flush();

        String period = "2026-27";
        jdbcTemplate.update(
                "INSERT INTO sales_invoice_sequences (branch_id, fiscal_period, last_sequence) "
                        + "VALUES (?, ?, ?)",
                fixture.branchId(),
                period,
                1L
        );
        SalesInvoice invoice = new SalesInvoice(
                order,
                "INV-" + fixture.suffix(),
                period,
                1,
                "BR-" + fixture.suffix().substring(0, 6),
                "Branch snapshot",
                "Branch address snapshot",
                "Customer snapshot",
                "9000000000",
                null,
                "Customer address snapshot",
                new BigDecimal("250.00"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("250.00"),
                entityManager.getReference(User.class, fixture.userId())
        );
        entityManager.persist(invoice);
        entityManager.flush();
        SalesInvoiceItem invoiceItem = new SalesInvoiceItem(
                invoice,
                orderItem,
                "SKU-SNAPSHOT",
                "Invoice-time chair",
                "DINING",
                "Invoice-time description",
                "Oak",
                "45 x 50 x 90 cm",
                "https://example.test/invoice-chair.png",
                1,
                new BigDecimal("250.00"),
                SalesDiscountType.NONE,
                BigDecimal.ZERO,
                new BigDecimal("250.00"),
                BigDecimal.ZERO,
                null,
                BigDecimal.ZERO,
                new BigDecimal("250.00"),
                BigDecimal.ZERO,
                new BigDecimal("250.00")
        );
        entityManager.persist(invoiceItem);
        entityManager.flush();

        assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                "UPDATE sales_invoices SET customer_name_snapshot = ? WHERE id = ?",
                "Changed",
                invoice.getId()
        ));
        assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                "DELETE FROM sales_invoices WHERE id = ?",
                invoice.getId()
        ));
        assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                "UPDATE sales_invoice_items SET product_name_snapshot = ? WHERE id = ?",
                "Changed",
                invoiceItem.getId()
        ));
        assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                "DELETE FROM sales_invoice_items WHERE id = ?",
                invoiceItem.getId()
        ));
        assertEquals("Customer snapshot", jdbcTemplate.queryForObject(
                "SELECT customer_name_snapshot FROM sales_invoices WHERE id = ?",
                String.class,
                invoice.getId()
        ));
        assertEquals("Invoice-time chair", jdbcTemplate.queryForObject(
                "SELECT product_name_snapshot FROM sales_invoice_items WHERE id = ?",
                String.class,
                invoiceItem.getId()
        ));
        assertEquals("https://example.test/invoice-chair.png", jdbcTemplate.queryForObject(
                "SELECT product_image_url_snapshot FROM sales_invoice_items WHERE id = ?",
                String.class,
                invoiceItem.getId()
        ));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sales_invoices WHERE id = ?",
                Integer.class,
                invoice.getId()
        ));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sales_invoice_items WHERE id = ?",
                Integer.class,
                invoiceItem.getId()
        ));
        assertNotNull(invoice.getInvoiceNumber());
    }

    private Fixture fixture() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Long branchId = insert(
                "INSERT INTO branches (code, name, address) VALUES (?, ?, ?)",
                "S" + suffix.substring(0, 7),
                "Sales test " + suffix,
                "Sales test address"
        );
        Long userId = insert(
                "INSERT INTO users (username, password_hash, role, branch_id, active) "
                        + "VALUES (?, ?, 'ADMIN', NULL, TRUE)",
                "sales-admin-" + suffix,
                "unused"
        );
        Long customerId = insert(
                "INSERT INTO customers "
                        + "(name, phone, email, address, branch_id, created_by, updated_by) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                "Customer " + suffix,
                "9" + suffix.substring(0, 9),
                null,
                "Customer address",
                branchId,
                userId,
                userId
        );
        Long productId = insert(
                "INSERT INTO products "
                        + "(sku, name, category, description, cost_price, selling_price, "
                        + "created_by, updated_by) VALUES (?, ?, 'DINING', ?, ?, ?, ?, ?)",
                "SKU-" + suffix,
                "Oak chair " + suffix,
                "Test product",
                new BigDecimal("100.00"),
                new BigDecimal("250.00"),
                userId,
                userId
        );
        return new Fixture(suffix, branchId, userId, customerId, productId);
    }

    private GstFixture gstFixture() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Long branchId = insert(
                "INSERT INTO branches (code, name, address) VALUES (?, ?, ?)",
                "G" + suffix.substring(0, 7),
                "GST test " + suffix,
                "GST test address"
        );
        Long userId = insert(
                "INSERT INTO users (username, password_hash, role, branch_id, active) "
                        + "VALUES (?, ?, 'ADMIN', NULL, TRUE)",
                "gst-admin-" + suffix,
                "unused"
        );
        return new GstFixture("GST-" + suffix, branchId, userId);
    }

    private boolean insertGstAfterBarrier(
            CountDownLatch ready,
            CountDownLatch start,
            GstFixture fixture,
            LocalDate effectiveFrom
    ) throws InterruptedException {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("GST insert concurrency barrier timed out");
        }
        try {
            addGstConfiguration(
                    fixture.userId(),
                    fixture.code(),
                    new BigDecimal("18.00"),
                    effectiveFrom,
                    null,
                    true
            );
            return true;
        } catch (DataAccessException exception) {
            if (isGstBusinessRejection(exception)) {
                return false;
            }
            throw exception;
        }
    }

    private boolean updateGstAfterBarrier(
            CountDownLatch ready,
            CountDownLatch start,
            Long userId,
            Long configurationId,
            LocalDate effectiveFrom,
            LocalDate effectiveTo
    ) throws InterruptedException {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("GST update concurrency barrier timed out");
        }
        try {
            updateGstConfiguration(
                    configurationId,
                    null,
                    new BigDecimal("18.00"),
                    effectiveFrom,
                    effectiveTo,
                    userId
            );
            return true;
        } catch (DataAccessException exception) {
            if (isGstBusinessRejection(exception)) {
                return false;
            }
            throw exception;
        }
    }

    private boolean activateGstAfterBarrier(
            CountDownLatch ready,
            CountDownLatch start,
            Long userId,
            Long configurationId
    ) throws InterruptedException {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("GST activation concurrency barrier timed out");
        }
        try {
            setGstConfigurationActive(
                    configurationId,
                    null,
                    true,
                    userId
            );
            return true;
        } catch (DataAccessException exception) {
            if (isGstBusinessRejection(exception)) {
                return false;
            }
            throw exception;
        }
    }

    private static boolean isGstBusinessRejection(DataAccessException exception) {
        Throwable cause = exception;
        while (cause != null) {
            if (cause instanceof SQLException sqlException
                    && "45000".equals(sqlException.getSQLState())) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }

    private long allocateAfterBarrier(
            CountDownLatch ready,
            CountDownLatch start,
            SalesInvoiceSequenceId sequenceId
    ) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Invoice sequence concurrency barrier timed out");
        }

        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        Long allocated = transaction.execute(status -> {
            invoiceSequenceRepository.ensureSequenceRow(
                    sequenceId.getBranchId(),
                    sequenceId.getFiscalPeriod()
            );
            SalesInvoiceSequence sequence = invoiceSequenceRepository
                    .findByIdForUpdate(sequenceId)
                    .orElseThrow();
            long next = sequence.allocateNext();
            invoiceSequenceRepository.saveAndFlush(sequence);
            return next;
        });
        if (allocated == null) {
            throw new IllegalStateException("Invoice sequence allocation returned no value");
        }
        return allocated;
    }

    private static Long getAllocation(Future<Long> allocation) {
        try {
            return allocation.get(10, TimeUnit.SECONDS);
        } catch (Exception exception) {
            throw new AssertionError("Concurrent invoice allocation failed", exception);
        }
    }

    private Long insertGstConfiguration(
            Long userId,
            String code,
            BigDecimal rate,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            boolean active
    ) {
        addGstConfiguration(
                userId,
                code,
                rate,
                effectiveFrom,
                effectiveTo,
                active
        );
        return jdbcTemplate.queryForObject(
                "SELECT id FROM gst_configurations WHERE gst_code = ? AND effective_from = ?",
                Long.class,
                code,
                effectiveFrom
        );
    }

    private int activeConfigurationCount(String code) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM gst_configurations "
                        + "WHERE gst_code = ? AND active = TRUE",
                Integer.class,
                code
        );
    }

    private LocalDate configurationEffectiveTo(Long configurationId) {
        return jdbcTemplate.queryForObject(
                "SELECT effective_to FROM gst_configurations WHERE id = ?",
                LocalDate.class,
                configurationId
        );
    }

    private int codeLockCount(String code) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM gst_configuration_code_locks WHERE gst_code = ?",
                Integer.class,
                code
        );
    }

    private boolean activeGstRangesOverlap(String code) {
        return jdbcTemplate.queryForObject(
                "SELECT EXISTS ("
                        + "SELECT 1 FROM gst_configurations first_configuration "
                        + "JOIN gst_configurations second_configuration "
                        + "ON second_configuration.gst_code = first_configuration.gst_code "
                        + "AND second_configuration.id > first_configuration.id "
                        + "AND second_configuration.active = TRUE "
                        + "AND first_configuration.effective_from < "
                        + "COALESCE(second_configuration.effective_to, '9999-12-31') "
                        + "AND second_configuration.effective_from < "
                        + "COALESCE(first_configuration.effective_to, '9999-12-31') "
                        + "WHERE first_configuration.gst_code = ? "
                        + "AND first_configuration.active = TRUE"
                        + ")",
                Boolean.class,
                code
        );
    }

    private void addGstConfiguration(
            Long userId,
            String code,
            BigDecimal rate,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            boolean active
    ) {
        callProcedure(
                "{call sp_gst_configuration_create(?, ?, ?, ?, ?, ?)}",
                code,
                rate,
                effectiveFrom,
                effectiveTo,
                active,
                userId
        );
    }

    private void updateGstConfiguration(
            Long configurationId,
            String code,
            BigDecimal rate,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            Long updatedBy
    ) {
        String gstCode = code == null
                ? jdbcTemplate.queryForObject(
                "SELECT gst_code FROM gst_configurations WHERE id = ?",
                String.class,
                configurationId
        )
                : code;
        callProcedure(
                "{call sp_gst_configuration_update(?, ?, ?, ?, ?, ?)}",
                configurationId,
                gstCode,
                rate,
                effectiveFrom,
                effectiveTo,
                updatedBy
        );
    }

    private void setGstConfigurationActive(
            Long configurationId,
            String code,
            boolean active,
            Long updatedBy
    ) {
        String gstCode = code == null
                ? jdbcTemplate.queryForObject(
                "SELECT gst_code FROM gst_configurations WHERE id = ?",
                String.class,
                configurationId
        )
                : code;
        callProcedure(
                "{call sp_gst_configuration_set_active(?, ?, ?, ?)}",
                configurationId,
                gstCode,
                active,
                updatedBy
        );
    }

    private void deleteGstConfiguration(Long configurationId, String gstCode) {
        callProcedure(
                "{call sp_gst_configuration_delete(?, ?)}",
                configurationId,
                gstCode
        );
    }

    private void deleteGstConfigurationsForCode(String gstCode) {
        List<Long> configurationIds = jdbcTemplate.queryForList(
                "SELECT id FROM gst_configurations WHERE gst_code = ?",
                Long.class,
                gstCode
        );
        configurationIds.forEach(id -> deleteGstConfiguration(id, gstCode));
    }

    private void callProcedure(String sql, Object... parameters) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
                    try (CallableStatement statement = connection.prepareCall(sql)) {
                        for (int index = 0; index < parameters.length; index++) {
                            statement.setObject(index + 1, parameters[index]);
                        }
                        boolean hasResultSet = statement.execute();
                        while (true) {
                            if (hasResultSet) {
                                try (var resultSet = statement.getResultSet()) {
                                    while (resultSet.next()) {
                                    }
                                }
                            } else if (statement.getUpdateCount() == -1) {
                                break;
                            }
                            hasResultSet = statement.getMoreResults();
                        }
                        return null;
                    }
                })
        );
    }

    private Long insertOrder(Long branchId, Long customerId, Long userId) {
        return insert(
                "INSERT INTO sales_orders "
                        + "(branch_id, customer_id, created_by, updated_by) VALUES (?, ?, ?, ?)",
                branchId,
                customerId,
                userId,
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

    private record Fixture(
            String suffix,
            Long branchId,
            Long userId,
            Long customerId,
            Long productId
    ) {
    }

    private record GstFixture(String code, Long branchId, Long userId) {
    }
}

