package com.furnitureshop.product;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class ProductManagementIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ProductService productService;

    @Test
    void productLifecycleAndBranchAssignmentKeepFinishedGoodsSeparateFromMaterials() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Long firstBranchId = insert(
                "INSERT INTO branches (code, name, address) VALUES (?, ?, ?)",
                "P1" + suffix.substring(0, 6),
                "Product test branch " + suffix,
                "Test address"
        );
        Long secondBranchId = insert(
                "INSERT INTO branches (code, name, address) VALUES (?, ?, ?)",
                "P2" + suffix.substring(0, 6),
                "Product test branch two " + suffix,
                "Test address"
        );
        String adminName = "product-admin-" + suffix;
        String managerName = "product-manager-" + suffix;
        Long adminId = insert(
                "INSERT INTO users (username, password_hash, role, branch_id, active) "
                        + "VALUES (?, ?, 'ADMIN', NULL, TRUE)",
                adminName,
                "unused"
        );
        Long managerId = insert(
                "INSERT INTO users (username, password_hash, role, branch_id, active) "
                        + "VALUES (?, ?, 'BRANCH_MANAGER', ?, TRUE)",
                managerName,
                "unused",
                firstBranchId
        );
        Long materialId = insert(
                "INSERT INTO materials "
                        + "(name, brand, specification, unit, price, stock, branch_id, "
                        + "created_by, updated_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "Raw material " + suffix,
                "Test brand",
                "Test specification",
                "unit",
                new BigDecimal("4.00"),
                new BigDecimal("8.000"),
                firstBranchId,
                adminId,
                adminId
        );

        try {
            ProductResponse created = productService.create(
                    request("fur-lr-" + suffix),
                    adminName
            );
            assertEquals("FUR-LR-" + suffix.toUpperCase(java.util.Locale.ROOT), created.sku());
            assertTrue(created.active());
            assertNotNull(created.createdAt());
            assertNotNull(created.updatedAt());
            assertEquals(0L, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM product_branch_inventory WHERE product_id = ?",
                    Long.class,
                    created.id()
            ));

            assertThrows(
                    ResponseStatusException.class,
                    () -> productService.create(
                            request(created.sku().toLowerCase(java.util.Locale.ROOT)),
                            adminName
                    )
            );

            ProductBranchAssignmentResponse assignment =
                    productService.assignToBranch(
                            created.id(),
                            firstBranchId,
                            adminName
                    );
            assertEquals(0L, assignment.quantity());
            assertEquals(firstBranchId, assignment.branchId());
            assertNotNull(assignment.createdAt());

            assertEquals(
                    0L,
                    productService.list(null, null, null, managerName).stream()
                            .filter(product -> product.id().equals(created.id()))
                            .findFirst()
                            .orElseThrow()
                            .branchQuantity()
            );
            assertThrows(
                    ResponseStatusException.class,
                    () -> productService.list(
                            secondBranchId,
                            null,
                            null,
                            managerName
                    )
            );
            assertThrows(
                    ResponseStatusException.class,
                    () -> productService.assignToBranch(
                            created.id(),
                            secondBranchId,
                            managerName
                    )
            );
            assertThrows(
                    ResponseStatusException.class,
                    () -> productService.create(request("MANAGER-" + suffix), managerName)
            );
            assertThrows(
                    ResponseStatusException.class,
                    () -> productService.update(
                            created.id(),
                            updateRequest(created, "Manager edit"),
                            managerName
                    )
            );

            ProductResponse updated = productService.update(
                    created.id(),
                    updateRequest(created, "Updated furniture"),
                    adminName
            );
            assertEquals("Updated furniture", updated.name());
            assertEquals(created.version() + 1, updated.version());

            ProductResponse inactive = productService.setActive(
                    created.id(),
                    new ProductStatusRequest(false, updated.version()),
                    adminName
            );
            assertFalse(inactive.active());
            ProductResponse reactivated = productService.setActive(
                    created.id(),
                    new ProductStatusRequest(true, inactive.version()),
                    adminName
            );
            assertTrue(reactivated.active());

            assertEquals(0L, jdbcTemplate.queryForObject(
                    "SELECT quantity FROM product_branch_inventory "
                            + "WHERE branch_id = ? AND product_id = ?",
                    Long.class,
                    firstBranchId,
                    created.id()
            ));
            assertEquals(
                    new BigDecimal("8.000"),
                    jdbcTemplate.queryForObject(
                            "SELECT stock FROM materials WHERE id = ?",
                            BigDecimal.class,
                            materialId
                    )
            );
            assertThrows(
                    ResponseStatusException.class,
                    () -> productService.assignToBranch(
                            created.id(),
                            firstBranchId,
                            adminName
                    )
            );
            assertEquals(1L, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM product_branch_inventory WHERE product_id = ?",
                    Long.class,
                    created.id()
            ));
        } finally {
            jdbcTemplate.update(
                    "DELETE FROM product_branch_inventory WHERE branch_id IN (?, ?)",
                    firstBranchId,
                    secondBranchId
            );
            jdbcTemplate.update(
                    "DELETE FROM products WHERE sku = ?",
                    "FUR-LR-" + suffix.toUpperCase(java.util.Locale.ROOT)
            );
            jdbcTemplate.update("DELETE FROM materials WHERE id = ?", materialId);
            jdbcTemplate.update("DELETE FROM users WHERE id IN (?, ?)", adminId, managerId);
            jdbcTemplate.update("DELETE FROM branches WHERE id IN (?, ?)",
                    firstBranchId, secondBranchId);
        }
    }

    @Test
    void productRequestsHaveNoStockFields() {
        assertFalse(java.util.Arrays.stream(CreateProductRequest.class.getRecordComponents())
                .anyMatch(component -> component.getName().toLowerCase().contains("stock")
                        || component.getName().toLowerCase().contains("quantity")));
        assertFalse(java.util.Arrays.stream(UpdateProductRequest.class.getRecordComponents())
                .anyMatch(component -> component.getName().toLowerCase().contains("stock")
                        || component.getName().toLowerCase().contains("quantity")));
    }

    private static CreateProductRequest request(String sku) {
        return new CreateProductRequest(
                sku,
                "Oak dining chair",
                ProductCategory.DINING,
                "Solid oak dining chair",
                new BigDecimal("75.00"),
                new BigDecimal("149.00"),
                null,
                "Solid oak",
                "45 x 50 x 90 cm",
                true
        );
    }

    private static UpdateProductRequest updateRequest(
            ProductResponse product,
            String name
    ) {
        return new UpdateProductRequest(
                product.sku(),
                name,
                product.category(),
                product.description(),
                product.costPrice(),
                product.unitPrice(),
                product.imageUrl(),
                product.material(),
                product.dimensions(),
                true,
                product.version()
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
