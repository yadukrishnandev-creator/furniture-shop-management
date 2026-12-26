package com.furnitureshop.inventory;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.branch.BranchRepository;
import com.furnitureshop.product.Product;
import com.furnitureshop.product.ProductBranchInventory;
import com.furnitureshop.product.ProductBranchInventoryRepository;
import com.furnitureshop.product.ProductCategory;
import com.furnitureshop.user.Role;
import com.furnitureshop.user.User;
import com.furnitureshop.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.lang.reflect.Field;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductInventoryServiceTest {

    @Mock
    private com.furnitureshop.material.MaterialRepository materialRepository;

    @Mock
    private BranchRepository branchRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private InventoryTransactionRepository transactionRepository;

    @Mock
    private ProductBranchInventoryRepository productInventoryRepository;

    @Mock
    private ProductInventoryTransactionRepository productTransactionRepository;

    @Mock
    private EntityManager entityManager;

    @InjectMocks
    private InventoryService inventoryService;

    private Branch branch;
    private User manager;
    private Product product;
    private ProductBranchInventory inventory;
    private ProductInventoryTransaction savedMovement;

    @BeforeEach
    void setUp() throws Exception {
        branch = new Branch("TST", "Test Branch", "Test address");
        setId(branch, 1L);
        manager = new User("manager", "hash", Role.BRANCH_MANAGER, branch);
        product = new Product(
                "SOFA-001",
                "Oak sofa",
                ProductCategory.LIVING_ROOM,
                "Three-seat sofa",
                new BigDecimal("100.00"),
                new BigDecimal("200.00"),
                null,
                "Oak",
                "200 x 90 x 80 cm",
                true,
                manager
        );
        setId(product, 10L);
        inventory = new ProductBranchInventory(branch, product);
        inventory.updateQuantity(10L);

        lenient().when(userRepository.findByUsername("manager"))
                .thenReturn(Optional.of(manager));
        lenient().when(branchRepository.findById(1L)).thenReturn(Optional.of(branch));
        lenient().when(productInventoryRepository.findByBranchIdAndProductIdForUpdate(1L, 10L))
                .thenAnswer(invocation -> Optional.of(inventory));
        lenient().when(productInventoryRepository.saveAndFlush(any(ProductBranchInventory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(productTransactionRepository.saveAndFlush(
                any(ProductInventoryTransaction.class)
        )).thenAnswer(invocation -> {
            ProductInventoryTransaction movement = invocation.getArgument(0);
            setId(movement, 20L);
            savedMovement = movement;
            return movement;
        });
        lenient().when(productTransactionRepository.findById(20L))
                .thenAnswer(invocation -> Optional.ofNullable(savedMovement));
    }

    @Test
    void stockInUpdatesProductQuantityAndRecordsMovement() {
        ProductInventoryTransaction movement = inventoryService.productStockIn(
                1L,
                10L,
                2L,
                ProductInventoryReferenceType.MANUAL_RECEIPT,
                99L,
                "manager"
        );

        assertEquals(12L, inventory.getQuantity());
        assertEquals(ProductInventoryTransactionType.STOCK_IN, movement.getTransactionType());
        assertEquals(10L, movement.getPreviousStock());
        assertEquals(12L, movement.getNewStock());
        assertEquals(2L, movement.getQuantity());
        verify(productInventoryRepository)
                .findByBranchIdAndProductIdForUpdate(1L, 10L);
        verify(entityManager).detach(movement);
    }

    @Test
    void stockOutAndAdjustmentUpdateOnlyProductQuantity() {
        ProductInventoryTransaction issue = inventoryService.productStockOut(
                1L,
                10L,
                3L,
                ProductInventoryReferenceType.MANUAL_ISSUE,
                100L,
                "manager"
        );
        assertEquals(7L, inventory.getQuantity());
        assertEquals(ProductInventoryTransactionType.STOCK_OUT, issue.getTransactionType());

        ProductInventoryTransaction adjustment = inventoryService.adjustProductStock(
                1L,
                10L,
                -2L,
                "Physical count",
                "manager"
        );
        assertEquals(5L, inventory.getQuantity());
        assertEquals(ProductInventoryTransactionType.ADJUSTMENT,
                adjustment.getTransactionType());
        assertEquals(2L, adjustment.getQuantity());
        assertEquals("Physical count", adjustment.getReason());

        verifyNoMaterialStockWrites();
    }

    @Test
    void rejectsInsufficientStockWithoutWritingInventoryOrAudit() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.productStockOut(
                        1L,
                        10L,
                        11L,
                        ProductInventoryReferenceType.MANUAL_ISSUE,
                        101L,
                        "manager"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(10L, inventory.getQuantity());
        verify(productInventoryRepository, never())
                .saveAndFlush(any(ProductBranchInventory.class));
        verify(productTransactionRepository, never())
                .saveAndFlush(any(ProductInventoryTransaction.class));
    }

    @Test
    void exactReferenceRetryReturnsExistingMovementWithoutChangingStock() throws Exception {
        ProductInventoryTransaction previous = new ProductInventoryTransaction(
                branch,
                product,
                ProductInventoryTransactionType.STOCK_IN,
                2L,
                8L,
                10L,
                ProductInventoryReferenceType.MANUAL_RECEIPT,
                99L,
                null,
                manager
        );
        when(productTransactionRepository
                .findByBranchIdAndProductIdAndReferenceTypeAndReferenceId(
                        1L,
                        10L,
                        ProductInventoryReferenceType.MANUAL_RECEIPT,
                        99L
                ))
                .thenReturn(Optional.of(previous));

        ProductInventoryTransaction result = inventoryService.productStockIn(
                1L,
                10L,
                2L,
                ProductInventoryReferenceType.MANUAL_RECEIPT,
                99L,
                "manager"
        );

        assertEquals(previous, result);
        assertEquals(10L, inventory.getQuantity());
        verify(productInventoryRepository, never())
                .saveAndFlush(any(ProductBranchInventory.class));
        verify(productTransactionRepository, never())
                .saveAndFlush(any(ProductInventoryTransaction.class));
    }

    @Test
    void changedPayloadForUsedReferenceReturnsConflict() throws Exception {
        ProductInventoryTransaction previous = new ProductInventoryTransaction(
                branch,
                product,
                ProductInventoryTransactionType.STOCK_IN,
                2L,
                8L,
                10L,
                ProductInventoryReferenceType.MANUAL_RECEIPT,
                99L,
                null,
                manager
        );
        when(productTransactionRepository
                .findByBranchIdAndProductIdAndReferenceTypeAndReferenceId(
                        1L,
                        10L,
                        ProductInventoryReferenceType.MANUAL_RECEIPT,
                        99L
                ))
                .thenReturn(Optional.of(previous));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.productStockIn(
                        1L,
                        10L,
                        3L,
                        ProductInventoryReferenceType.MANUAL_RECEIPT,
                        99L,
                        "manager"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(10L, inventory.getQuantity());
    }

    @Test
    void stockOutMayIssueInactiveProductButStockInMayNot() throws Exception {
        Product inactiveProduct = new Product(
                "SOFA-002",
                "Inactive sofa",
                ProductCategory.LIVING_ROOM,
                "Description",
                new BigDecimal("100.00"),
                new BigDecimal("200.00"),
                null,
                null,
                null,
                false,
                manager
        );
        setId(inactiveProduct, 10L);
        inventory = new ProductBranchInventory(branch, inactiveProduct);
        inventory.updateQuantity(3L);

        ResponseStatusException stockInException = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.productStockIn(
                        1L,
                        10L,
                        1L,
                        ProductInventoryReferenceType.MANUAL_RECEIPT,
                        105L,
                        "manager"
                )
        );
        assertEquals(HttpStatus.CONFLICT, stockInException.getStatusCode());

        ProductInventoryTransaction stockOut = inventoryService.productStockOut(
                1L,
                10L,
                1L,
                ProductInventoryReferenceType.MANUAL_ISSUE,
                106L,
                "manager"
        );
        assertEquals(ProductInventoryTransactionType.STOCK_OUT, stockOut.getTransactionType());
        assertEquals(2L, inventory.getQuantity());
    }

    @Test
    void staffAndOtherBranchManagersCannotMutateAnotherBranch() throws Exception {
        User staff = new User("staff", "hash", Role.STAFF, branch);
        when(userRepository.findByUsername("staff")).thenReturn(Optional.of(staff));
        ResponseStatusException staffException = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.productStockIn(
                        1L,
                        10L,
                        1L,
                        ProductInventoryReferenceType.MANUAL_RECEIPT,
                        102L,
                        "staff"
                )
        );
        assertEquals(HttpStatus.FORBIDDEN, staffException.getStatusCode());

        Branch otherBranch = new Branch("OTH", "Other Branch", "Other address");
        setId(otherBranch, 2L);
        User otherManager = new User(
                "other-manager",
                "hash",
                Role.BRANCH_MANAGER,
                otherBranch
        );
        when(userRepository.findByUsername("other-manager"))
                .thenReturn(Optional.of(otherManager));
        ResponseStatusException branchException = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.productStockOut(
                        1L,
                        10L,
                        1L,
                        ProductInventoryReferenceType.MANUAL_ISSUE,
                        103L,
                        "other-manager"
                )
        );
        assertEquals(HttpStatus.FORBIDDEN, branchException.getStatusCode());
        verify(productInventoryRepository, never())
                .findByBranchIdAndProductIdForUpdate(1L, 10L);
    }

    @Test
    void rejectsOverflowAndInvalidAdjustment() {
        inventory.updateQuantity(Long.MAX_VALUE);
        ResponseStatusException overflow = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.productStockIn(
                        1L,
                        10L,
                        1L,
                        ProductInventoryReferenceType.MANUAL_RECEIPT,
                        104L,
                        "manager"
                )
        );
        assertEquals(HttpStatus.BAD_REQUEST, overflow.getStatusCode());

        ResponseStatusException zero = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.adjustProductStock(1L, 10L, 0L, "Count", "manager")
        );
        assertEquals(HttpStatus.BAD_REQUEST, zero.getStatusCode());
    }

    private void verifyNoMaterialStockWrites() {
        verify(materialRepository, never()).saveAndFlush(any());
        verify(transactionRepository, never()).saveAndFlush(any());
    }

    private static void setId(Object entity, Long id) throws Exception {
        Field idField = entity.getClass().getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(entity, id);
    }
}
