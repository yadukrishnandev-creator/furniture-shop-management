package com.furnitureshop.inventory;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.branch.BranchRepository;
import com.furnitureshop.material.MaterialRepository;
import com.furnitureshop.user.Role;
import com.furnitureshop.user.User;
import com.furnitureshop.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

@Service
public class InventoryQueryService {

    private static final Sort TRANSACTION_SORT = Sort.by(
            Sort.Order.desc("createdAt"),
            Sort.Order.desc("id")
    );
    private static final Sort MATERIAL_SORT = Sort.by(
            Sort.Order.asc("name"),
            Sort.Order.asc("id")
    );

    private final MaterialRepository materialRepository;
    private final InventoryTransactionRepository transactionRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;

    public InventoryQueryService(
            MaterialRepository materialRepository,
            InventoryTransactionRepository transactionRepository,
            BranchRepository branchRepository,
            UserRepository userRepository
    ) {
        this.materialRepository = materialRepository;
        this.transactionRepository = transactionRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public Page<InventoryMaterialResponse> inventory(
            Long branchId,
            Pageable pageable,
            String username
    ) {
        User user = currentUser(username);
        Long authorizedBranchId = authorizedBranchId(user, branchId);
        return materialRepository.findInventory(
                authorizedBranchId,
                false,
                withSort(pageable, MATERIAL_SORT)
        );
    }

    @Transactional(readOnly = true)
    public InventoryMaterialResponse material(
            Long materialId,
            Long branchId,
            String username
    ) {
        requirePositiveId(materialId, "Material ID");
        User user = currentUser(username);
        Long authorizedBranchId = authorizedBranchId(user, branchId);

        InventoryMaterialResponse material = materialRepository
                .findInventoryById(materialId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Material not found"
                ));
        if (authorizedBranchId != null
                && !authorizedBranchId.equals(material.branchId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Material not found in the requested branch"
            );
        }
        return material;
    }

    @Transactional(readOnly = true)
    public Page<InventoryMaterialResponse> lowStock(
            Long branchId,
            Pageable pageable,
            String username
    ) {
        User user = currentUser(username);
        Long authorizedBranchId = authorizedBranchId(user, branchId);
        return materialRepository.findInventory(
                authorizedBranchId,
                true,
                withSort(pageable, MATERIAL_SORT)
        );
    }

    @Transactional(readOnly = true)
    public Page<InventoryMovementResponse> transactions(
            Long branchId,
            Long materialId,
            InventoryTransactionType transactionType,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable,
            String username
    ) {
        User user = currentUser(username);
        Long authorizedBranchId = authorizedBranchId(user, branchId);
        validateDateRange(fromDate, toDate);
        if (materialId != null) {
            requirePositiveId(materialId, "Material ID");
            InventoryMaterialResponse material = materialRepository
                    .findInventoryById(materialId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Material not found"
                    ));
            if (authorizedBranchId != null
                    && !authorizedBranchId.equals(material.branchId())) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Material not found in the requested branch"
                );
            }
        }

        LocalDateTime start = fromDate == null ? null : fromDate.atStartOfDay();
        LocalDateTime endExclusive = toDate == null
                ? null
                : toDate.plusDays(1).atStartOfDay();

        Pageable sortedPage = withSort(pageable, TRANSACTION_SORT);
        return transactionRepository.search(
                        authorizedBranchId,
                        materialId,
                        transactionType,
                        start,
                        endExclusive,
                        sortedPage
                )
                .map(InventoryMovementResponse::from);
    }

    private User currentUser(String username) {
        return userRepository.findByUsername(username)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User not found or inactive"
                ));
    }

    private Long authorizedBranchId(User user, Long requestedBranchId) {
        if (requestedBranchId != null) {
            requirePositiveId(requestedBranchId, "Branch ID");
        }
        if (user.getRole() == Role.ADMIN) {
            if (requestedBranchId == null) {
                return null;
            }
            return activeBranch(requestedBranchId).getId();
        }

        if (user.getBranch() == null || user.getBranch().getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User is not assigned to a branch"
            );
        }
        Long assignedBranchId = user.getBranch().getId();
        if (requestedBranchId != null
                && !Objects.equals(assignedBranchId, requestedBranchId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Access denied for this branch"
            );
        }
        return activeBranch(assignedBranchId).getId();
    }

    private Branch activeBranch(Long branchId) {
        return branchRepository.findById(branchId)
                .filter(Branch::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Branch not found or inactive"
                ));
    }

    private static void validateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "fromDate must be on or before toDate"
            );
        }
    }

    private static void requirePositiveId(Long id, String fieldName) {
        if (id == null || id <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " must be greater than zero"
            );
        }
    }

    private static Pageable withSort(Pageable pageable, Sort sort) {
        return PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                sort
        );
    }
}
