package com.furnitureshop.inventory;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.branch.BranchRepository;
import com.furnitureshop.product.ProductBranchInventory;
import com.furnitureshop.product.ProductBranchInventoryId;
import com.furnitureshop.product.ProductBranchInventoryRepository;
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
public class ProductInventoryQueryService {

    private static final Sort HISTORY_SORT = Sort.by(
            Sort.Order.desc("createdAt"),
            Sort.Order.desc("id")
    );

    private final ProductBranchInventoryRepository inventoryRepository;
    private final ProductInventoryTransactionRepository transactionRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;

    public ProductInventoryQueryService(
            ProductBranchInventoryRepository inventoryRepository,
            ProductInventoryTransactionRepository transactionRepository,
            BranchRepository branchRepository,
            UserRepository userRepository
    ) {
        this.inventoryRepository = inventoryRepository;
        this.transactionRepository = transactionRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public ProductStockResponse stock(
            Long productId,
            Long branchId,
            String username
    ) {
        requirePositiveId(productId, "Product ID");
        User user = currentUser(username);
        Long authorizedBranchId = authorizedBranchId(user, branchId);
        ProductBranchInventory inventory = inventoryRepository
                .findById(new ProductBranchInventoryId(authorizedBranchId, productId))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product inventory not found in the requested branch"
                ));
        return ProductStockResponse.from(inventory);
    }

    @Transactional(readOnly = true)
    public Page<ProductInventoryMovementResponse> transactions(
            Long branchId,
            Long productId,
            ProductInventoryTransactionType transactionType,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable,
            String username
    ) {
        User user = currentUser(username);
        Long authorizedBranchId = authorizedBranchId(user, branchId);
        if (productId != null) {
            requirePositiveId(productId, "Product ID");
            if (!inventoryRepository.existsById(
                    new ProductBranchInventoryId(authorizedBranchId, productId)
            )) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product inventory not found in the requested branch"
                );
            }
        }
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "fromDate must be on or before toDate"
            );
        }

        LocalDateTime start = fromDate == null ? null : fromDate.atStartOfDay();
        LocalDateTime endExclusive = toDate == null
                ? null
                : toDate.plusDays(1).atStartOfDay();
        Pageable sortedPage = PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                HISTORY_SORT
        );
        return transactionRepository.search(
                        authorizedBranchId,
                        productId,
                        transactionType,
                        start,
                        endExclusive,
                        sortedPage
                )
                .map(ProductInventoryMovementResponse::from);
    }

    private User currentUser(String username) {
        return userRepository.findByUsername(username)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User not found or inactive"
                ));
    }

    private Long authorizedBranchId(User user, Long branchId) {
        requirePositiveId(branchId, "Branch ID");
        if (user.getRole() != Role.ADMIN
                && (user.getBranch() == null
                || !Objects.equals(user.getBranch().getId(), branchId))) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Access denied for this branch"
            );
        }
        return branchRepository.findById(branchId)
                .filter(Branch::isActive)
                .map(Branch::getId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Branch not found or inactive"
                ));
    }

    private static void requirePositiveId(Long id, String fieldName) {
        if (id == null || id <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " must be greater than zero"
            );
        }
    }
}
