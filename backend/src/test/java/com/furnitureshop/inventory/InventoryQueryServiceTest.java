package com.furnitureshop.inventory;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.branch.BranchRepository;
import com.furnitureshop.material.MaterialRepository;
import com.furnitureshop.user.Role;
import com.furnitureshop.user.User;
import com.furnitureshop.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class InventoryQueryServiceTest {

    @Mock
    private MaterialRepository materialRepository;

    @Mock
    private InventoryTransactionRepository transactionRepository;

    @Mock
    private BranchRepository branchRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private InventoryQueryService queryService;

    private Branch branch;
    private User manager;

    @BeforeEach
    void setUp() throws Exception {
        branch = new Branch("TST", "Test Branch", "Test address");
        setId(branch, 1L);
        manager = new User("manager", "hash", Role.BRANCH_MANAGER, branch);
        lenient().when(userRepository.findByUsername("manager"))
                .thenReturn(Optional.of(manager));
        lenient().when(branchRepository.findById(1L)).thenReturn(Optional.of(branch));
    }

    @Test
    void managerInventoryIsScopedToAssignedBranch() {
        Pageable pageable = PageRequest.of(0, 20);
        Pageable sortedPageable = PageRequest.of(
                0, 20, Sort.by("name").and(Sort.by("id"))
        );
        when(materialRepository.findInventory(1L, false, sortedPageable))
                .thenReturn(new PageImpl<>(List.of()));

        queryService.inventory(null, pageable, "manager");

        verify(materialRepository).findInventory(1L, false, sortedPageable);
    }

    @Test
    void managerCannotReadAnotherBranch() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> queryService.inventory(2L, PageRequest.of(0, 20), "manager")
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void adminMayReadAllBranchesOrFilterToAnActiveBranch() {
        User admin = new User("admin", "hash", Role.ADMIN, null);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        Pageable pageable = PageRequest.of(0, 10);
        Pageable sortedPageable = PageRequest.of(
                0, 10, Sort.by("name").and(Sort.by("id"))
        );
        when(materialRepository.findInventory(null, false, sortedPageable))
                .thenReturn(new PageImpl<>(List.of()));
        when(materialRepository.findInventory(1L, false, sortedPageable))
                .thenReturn(new PageImpl<>(List.of()));

        queryService.inventory(null, pageable, "admin");
        queryService.inventory(1L, pageable, "admin");

        verify(materialRepository).findInventory(null, false, sortedPageable);
        verify(materialRepository).findInventory(1L, false, sortedPageable);
    }

    @Test
    void staffMayReadAssignedBranchLowStockAndCannotFilterAnotherBranch() {
        User staff = new User("staff", "hash", Role.STAFF, branch);
        when(userRepository.findByUsername("staff")).thenReturn(Optional.of(staff));
        Pageable pageable = PageRequest.of(0, 10);
        Pageable sortedPageable = PageRequest.of(
                0, 10, Sort.by("name").and(Sort.by("id"))
        );
        when(materialRepository.findInventory(1L, true, sortedPageable))
                .thenReturn(new PageImpl<>(List.of()));

        queryService.lowStock(null, pageable, "staff");

        verify(materialRepository).findInventory(1L, true, sortedPageable);
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> queryService.lowStock(2L, pageable, "staff")
        );
        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void transactionHistoryUsesDateRangeAndAssignedBranchWithStableSort() {
        Pageable pageable = PageRequest.of(0, 5);
        when(materialRepository.findInventoryById(10L)).thenReturn(Optional.of(
                new InventoryMaterialResponse(
                        10L, "Pine", "WoodCo", "Grade A", "kg",
                        java.math.BigDecimal.TEN, java.math.BigDecimal.ZERO,
                        1L, "TST", "Test Branch"
                )
        ));
        when(transactionRepository.search(
                eq(1L),
                eq(10L),
                eq(InventoryTransactionType.STOCK_OUT),
                eq(LocalDate.of(2026, 12, 1).atStartOfDay()),
                eq(LocalDate.of(2026, 12, 3).atStartOfDay()),
                org.mockito.ArgumentMatchers.any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of()));

        queryService.transactions(
                null,
                10L,
                InventoryTransactionType.STOCK_OUT,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 2),
                pageable,
                "manager"
        );

        verify(transactionRepository).search(
                eq(1L),
                eq(10L),
                eq(InventoryTransactionType.STOCK_OUT),
                eq(LocalDate.of(2026, 12, 1).atStartOfDay()),
                eq(LocalDate.of(2026, 12, 3).atStartOfDay()),
                org.mockito.ArgumentMatchers.argThat(sorted ->
                        sorted.getPageNumber() == 0
                                && sorted.getPageSize() == 5
                                && sorted.getSort().getOrderFor("createdAt").isDescending()
                                && sorted.getSort().getOrderFor("id").isDescending()
                )
        );
    }

    @Test
    void rejectsInvalidMaterialIdsAndReversedDateRanges() {
        ResponseStatusException invalidMaterial = assertThrows(
                ResponseStatusException.class,
                () -> queryService.transactions(
                        null, 0L, null, null, null,
                        PageRequest.of(0, 10), "manager"
                )
        );
        assertEquals(HttpStatus.BAD_REQUEST, invalidMaterial.getStatusCode());

        ResponseStatusException invalidDates = assertThrows(
                ResponseStatusException.class,
                () -> queryService.transactions(
                        null, null, null,
                        LocalDate.of(2026, 12, 2),
                        LocalDate.of(2026, 12, 1),
                        PageRequest.of(0, 10), "manager"
                )
        );
        assertEquals(HttpStatus.BAD_REQUEST, invalidDates.getStatusCode());
    }

    private static void setId(Object entity, Long id) throws Exception {
        var idField = entity.getClass().getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(entity, id);
    }
}
