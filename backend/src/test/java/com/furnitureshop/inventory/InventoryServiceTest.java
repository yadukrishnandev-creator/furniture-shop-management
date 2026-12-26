package com.furnitureshop.inventory;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.branch.BranchRepository;
import com.furnitureshop.material.Material;
import com.furnitureshop.material.MaterialRepository;
import com.furnitureshop.product.ProductBranchInventoryRepository;
import com.furnitureshop.user.Role;
import com.furnitureshop.user.User;
import com.furnitureshop.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private MaterialRepository materialRepository;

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
    private Material material;

    @BeforeEach
    void setUp() throws Exception {
        branch = new Branch("TST", "Test Branch", "Test address");
        setId(branch, 1L);
        manager = new User("manager", "hash", Role.BRANCH_MANAGER, branch);
        material = new Material(
                "Pine",
                "WoodCo",
                "Grade A",
                "kg",
                new BigDecimal("4.00"),
                branch,
                manager
        );
        material.increaseStock(new BigDecimal("10.000"), manager);
        setId(material, 10L);

        lenient().when(userRepository.findByUsername("manager"))
                .thenReturn(Optional.of(manager));
        lenient().when(branchRepository.findById(1L)).thenReturn(Optional.of(branch));
        lenient().when(materialRepository.findByIdAndBranchIdForUpdate(10L, 1L))
                .thenReturn(Optional.of(material));
        lenient().when(materialRepository.saveAndFlush(any(Material.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(transactionRepository.saveAndFlush(any(InventoryTransaction.class)))
                .thenAnswer(invocation -> {
                    InventoryTransaction transaction = invocation.getArgument(0);
                    setId(transaction, 20L);
                    when(entityManager.find(InventoryTransaction.class, 20L))
                            .thenReturn(transaction);
                    return transaction;
                });
    }

    @Test
    void stockInAddsQuantityAndRecordsAccurateSnapshots() {
        InventoryTransaction result = inventoryService.stockIn(
                1L,
                10L,
                new BigDecimal("2.500"),
                InventoryReferenceType.PURCHASE_RECEIPT,
                99L,
                "manager"
        );

        assertEquals(new BigDecimal("12.500"), material.getStock());
        assertMovement(
                result,
                InventoryTransactionType.STOCK_IN,
                "2.500",
                "10.000",
                "12.500"
        );
        assertEquals(InventoryReferenceType.PURCHASE_RECEIPT, result.getReferenceType());
        assertEquals(99L, result.getReferenceId());
    }

    @Test
    void stockOutSubtractsQuantityAndRecordsAccurateSnapshots() {
        InventoryTransaction result = inventoryService.stockOut(
                1L,
                10L,
                new BigDecimal("3.250"),
                InventoryReferenceType.SALE,
                42L,
                "manager"
        );

        assertEquals(new BigDecimal("6.750"), material.getStock());
        assertMovement(
                result,
                InventoryTransactionType.STOCK_OUT,
                "3.250",
                "10.000",
                "6.750"
        );
    }

    @Test
    void adminCanPerformStockOutAcrossBranches() throws Exception {
        User admin = new User("admin", "hash", Role.ADMIN, null);
        setUpActiveUser("admin", admin);

        InventoryTransaction result = inventoryService.stockOut(
                1L,
                10L,
                new BigDecimal("1.000"),
                InventoryReferenceType.SALE,
                43L,
                "admin"
        );

        assertEquals(new BigDecimal("9.000"), material.getStock());
        assertEquals(InventoryTransactionType.STOCK_OUT, result.getTransactionType());
        verify(materialRepository).findByIdAndBranchIdForUpdate(10L, 1L);
    }

    @Test
    void branchManagerCanPerformStockOutInAssignedBranch() {
        InventoryTransaction result = inventoryService.stockOut(
                1L,
                10L,
                new BigDecimal("1.000"),
                InventoryReferenceType.SALE,
                43L,
                "manager"
        );

        assertEquals(InventoryTransactionType.STOCK_OUT, result.getTransactionType());
        assertEquals(new BigDecimal("9.000"), material.getStock());
        verify(materialRepository).findByIdAndBranchIdForUpdate(10L, 1L);
    }

    @Test
    void staffCannotPerformStockOut() throws Exception {
        User staff = new User("staff", "hash", Role.STAFF, branch);
        setUpActiveUser("staff", staff);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.stockOut(
                        1L,
                        10L,
                        new BigDecimal("1.000"),
                        InventoryReferenceType.SALE,
                        43L,
                        "staff"
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        assertEquals(new BigDecimal("10.000"), material.getStock());
        verify(materialRepository, never())
                .findByIdAndBranchIdForUpdate(10L, 1L);
    }

    @Test
    void stockOutRejectsInsufficientStockWithoutPersistingChanges() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.stockOut(
                        1L,
                        10L,
                        new BigDecimal("11.000"),
                        InventoryReferenceType.SALE,
                        42L,
                        "manager"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(new BigDecimal("10.000"), material.getStock());
        verify(materialRepository, never()).saveAndFlush(any(Material.class));
        verify(transactionRepository, never())
                .saveAndFlush(any(InventoryTransaction.class));
    }

    @Test
    void positiveAdjustmentIncreasesStockAndStoresPositiveMagnitude() {
        InventoryTransaction result = inventoryService.adjustStock(
                1L,
                10L,
                new BigDecimal("4.000"),
                "Count correction",
                "manager"
        );

        assertEquals(new BigDecimal("14.000"), material.getStock());
        assertMovement(
                result,
                InventoryTransactionType.ADJUSTMENT,
                "4.000",
                "10.000",
                "14.000"
        );
        assertEquals(InventoryReferenceType.MANUAL_ADJUSTMENT, result.getReferenceType());
        assertEquals("Count correction", result.getReason());
    }

    @Test
    void adminCanAdjustStockAcrossBranches() throws Exception {
        User admin = new User("admin", "hash", Role.ADMIN, null);
        setUpActiveUser("admin", admin);

        InventoryTransaction result = inventoryService.adjustStock(
                1L,
                10L,
                new BigDecimal("1.000"),
                "Count correction",
                "admin"
        );

        assertEquals(new BigDecimal("11.000"), material.getStock());
        assertEquals(InventoryTransactionType.ADJUSTMENT, result.getTransactionType());
        verify(materialRepository).findByIdAndBranchIdForUpdate(10L, 1L);
    }

    @Test
    void staffCannotAdjustStock() throws Exception {
        User staff = new User("staff", "hash", Role.STAFF, branch);
        setUpActiveUser("staff", staff);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.adjustStock(
                        1L,
                        10L,
                        new BigDecimal("1.000"),
                        "Count correction",
                        "staff"
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        assertEquals(new BigDecimal("10.000"), material.getStock());
        verify(materialRepository, never())
                .findByIdAndBranchIdForUpdate(10L, 1L);
    }

    @Test
    void negativeAdjustmentDecreasesStockAndStoresPositiveMagnitude() {
        InventoryTransaction result = inventoryService.adjustStock(
                1L,
                10L,
                new BigDecimal("-2.500"),
                "Damaged stock correction",
                "manager"
        );

        assertEquals(new BigDecimal("7.500"), material.getStock());
        assertMovement(
                result,
                InventoryTransactionType.ADJUSTMENT,
                "2.500",
                "10.000",
                "7.500"
        );
    }

    @Test
    void adjustmentCannotReduceStockBelowZero() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.adjustStock(
                        1L,
                        10L,
                        new BigDecimal("-10.001"),
                        "Correction",
                        "manager"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(new BigDecimal("10.000"), material.getStock());
        verify(materialRepository, never()).saveAndFlush(any(Material.class));
        verify(transactionRepository, never())
                .saveAndFlush(any(InventoryTransaction.class));
    }

    @Test
    void adjustmentRejectsBlankReasonBeforeStockMutation() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.adjustStock(
                        1L,
                        10L,
                        new BigDecimal("1.000"),
                        " \t ",
                        "manager"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals(new BigDecimal("10.000"), material.getStock());
        verify(materialRepository, never()).saveAndFlush(any(Material.class));
    }

    @Test
    void auditInsertFailurePropagatesFromTransactionalStockMutation() throws Exception {
        when(transactionRepository.saveAndFlush(any(InventoryTransaction.class)))
                .thenThrow(new DataIntegrityViolationException("insert failed"));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.stockIn(
                        1L,
                        10L,
                        new BigDecimal("1.000"),
                        InventoryReferenceType.PURCHASE_RECEIPT,
                        99L,
                        "manager"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertTrue(InventoryService.class
                .getMethod(
                        "stockIn",
                        Long.class,
                        Long.class,
                        BigDecimal.class,
                        InventoryReferenceType.class,
                        Long.class,
                        String.class
                )
                .isAnnotationPresent(Transactional.class));
        InOrder order = inOrder(materialRepository, transactionRepository);
        order.verify(materialRepository).saveAndFlush(material);
        order.verify(transactionRepository)
                .saveAndFlush(any(InventoryTransaction.class));
    }

    @Test
    void rejectsMaterialFromAnotherBranchEvenIfLockQueryReturnsIt() throws Exception {
        Branch otherBranch = new Branch("OTH", "Other Branch", "Other address");
        setId(otherBranch, 2L);
        Material otherMaterial = new Material(
                "Oak",
                "WoodCo",
                "Grade B",
                "kg",
                new BigDecimal("5.00"),
                otherBranch,
                manager
        );
        setId(otherMaterial, 10L);
        when(materialRepository.findByIdAndBranchIdForUpdate(10L, 1L))
                .thenReturn(Optional.of(otherMaterial));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.stockOut(
                        1L,
                        10L,
                        new BigDecimal("0.500"),
                        InventoryReferenceType.SALE,
                        42L,
                        "manager"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(materialRepository, never()).saveAndFlush(any(Material.class));
        verify(transactionRepository, never())
                .saveAndFlush(any(InventoryTransaction.class));
    }

    @Test
    void stockInRejectsDuplicateReferenceForSameMaterial() {
        when(transactionRepository.existsByReferenceTypeAndReferenceIdAndMaterialId(
                InventoryReferenceType.PURCHASE_RECEIPT,
                99L,
                10L
        )).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> inventoryService.stockIn(
                        1L,
                        10L,
                        new BigDecimal("1.000"),
                        InventoryReferenceType.PURCHASE_RECEIPT,
                        99L,
                        "manager"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(new BigDecimal("10.000"), material.getStock());
        verify(materialRepository, never()).saveAndFlush(any(Material.class));
    }

    private static void assertMovement(
            InventoryTransaction transaction,
            InventoryTransactionType type,
            String quantity,
            String previousStock,
            String newStock
    ) {
        assertEquals(type, transaction.getTransactionType());
        assertEquals(new BigDecimal(quantity), transaction.getQuantity());
        assertEquals(new BigDecimal(previousStock), transaction.getPreviousStock());
        assertEquals(new BigDecimal(newStock), transaction.getNewStock());
    }

    private static void setId(Object entity, Long id) throws Exception {
        Field idField = entity.getClass().getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(entity, id);
    }

    private void setUpActiveUser(String username, User user) {
        when(userRepository.findByUsername(username)).thenReturn(Optional.of(user));
    }
}
