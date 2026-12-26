package com.furnitureshop.inventory;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.branch.BranchRepository;
import com.furnitureshop.material.Material;
import com.furnitureshop.material.MaterialRepository;
import com.furnitureshop.product.Product;
import com.furnitureshop.product.ProductBranchInventory;
import com.furnitureshop.product.ProductBranchInventoryRepository;
import com.furnitureshop.user.Role;
import com.furnitureshop.user.User;
import com.furnitureshop.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Objects;

@Service
public class InventoryService {

    private final MaterialRepository materialRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final InventoryTransactionRepository transactionRepository;
    private final ProductBranchInventoryRepository productInventoryRepository;
    private final ProductInventoryTransactionRepository productTransactionRepository;
    private final EntityManager entityManager;

    public InventoryService(
            MaterialRepository materialRepository,
            BranchRepository branchRepository,
            UserRepository userRepository,
            InventoryTransactionRepository transactionRepository,
            ProductBranchInventoryRepository productInventoryRepository,
            ProductInventoryTransactionRepository productTransactionRepository,
            EntityManager entityManager
    ) {
        this.materialRepository = materialRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
        this.productInventoryRepository = productInventoryRepository;
        this.productTransactionRepository = productTransactionRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public InventoryTransaction stockIn(
            Long branchId,
            Long materialId,
            BigDecimal quantity,
            InventoryReferenceType referenceType,
            Long referenceId,
            String username
    ) {
        User user = currentUser(username);
        requireManager(user);
        validateReference(referenceType, referenceId, true);
        return applyMovement(
                branchId,
                materialId,
                quantity,
                InventoryTransactionType.STOCK_IN,
                referenceType,
                referenceId,
                null,
                user
        );
    }

    @Transactional
    public InventoryTransaction stockOut(
            Long branchId,
            Long materialId,
            BigDecimal quantity,
            InventoryReferenceType referenceType,
            Long referenceId,
            String username
    ) {
        User user = currentUser(username);
        requireManager(user);
        validateReference(referenceType, referenceId, false);
        return applyMovement(
                branchId,
                materialId,
                quantity,
                InventoryTransactionType.STOCK_OUT,
                referenceType,
                referenceId,
                null,
                user
        );
    }

    @Transactional
    public InventoryTransaction adjustStock(
            Long branchId,
            Long materialId,
            BigDecimal quantityChange,
            String reason,
            String username
    ) {
        User user = currentUser(username);
        requireManager(user);

        if (quantityChange == null || quantityChange.signum() == 0) {
            throw badRequest("Adjustment quantity must not be zero");
        }
        validateDecimal(quantityChange.abs(), "Adjustment quantity");

        String normalizedReason = reason == null ? null : reason.strip();
        if (normalizedReason == null || normalizedReason.isEmpty()) {
            throw badRequest("A reason is required for stock adjustments");
        }
        if (normalizedReason.length() > 1000) {
            throw badRequest("Reason cannot exceed 1000 characters");
        }

        return applyMovement(
                branchId,
                materialId,
                quantityChange.abs(),
                InventoryTransactionType.ADJUSTMENT,
                InventoryReferenceType.MANUAL_ADJUSTMENT,
                null,
                normalizedReason,
                user,
                quantityChange.signum()
        );
    }

    @Transactional
    public ProductInventoryTransaction productStockIn(
            Long branchId,
            Long productId,
            Long quantity,
            ProductInventoryReferenceType referenceType,
            Long referenceId,
            String username
    ) {
        User user = currentUser(username);
        requireManager(user);
        validateProductReference(referenceType, referenceId);
        return applyProductMovement(
                branchId,
                productId,
                quantity,
                ProductInventoryTransactionType.STOCK_IN,
                referenceType,
                referenceId,
                null,
                user,
                1
        );
    }

    @Transactional
    public ProductInventoryTransaction productStockOut(
            Long branchId,
            Long productId,
            Long quantity,
            ProductInventoryReferenceType referenceType,
            Long referenceId,
            String username
    ) {
        User user = currentUser(username);
        requireManager(user);
        validateProductReference(referenceType, referenceId);
        return applyProductMovement(
                branchId,
                productId,
                quantity,
                ProductInventoryTransactionType.STOCK_OUT,
                referenceType,
                referenceId,
                null,
                user,
                -1
        );
    }

    @Transactional
    public ProductInventoryTransaction adjustProductStock(
            Long branchId,
            Long productId,
            Long quantityChange,
            String reason,
            String username
    ) {
        User user = currentUser(username);
        requireManager(user);
        if (quantityChange == null || quantityChange == 0
                || quantityChange == Long.MIN_VALUE) {
            throw badRequest("Adjustment quantity must be nonzero and supported");
        }
        String normalizedReason = normalizeProductReason(reason);
        return applyProductMovement(
                branchId,
                productId,
                Math.abs(quantityChange),
                ProductInventoryTransactionType.ADJUSTMENT,
                null,
                null,
                normalizedReason,
                user,
                quantityChange > 0 ? 1 : -1
        );
    }

    private ProductInventoryTransaction applyProductMovement(
            Long branchId,
            Long productId,
            Long quantity,
            ProductInventoryTransactionType transactionType,
            ProductInventoryReferenceType referenceType,
            Long referenceId,
            String reason,
            User user,
            int direction
    ) {
        requirePositiveId(branchId, "Branch ID");
        requirePositiveId(productId, "Product ID");
        if (quantity == null || quantity <= 0) {
            throw badRequest("Quantity must be greater than zero");
        }

        Branch branch = accessibleBranch(user, branchId);
        ProductBranchInventory inventory = productInventoryRepository
                .findByBranchIdAndProductIdForUpdate(branch.getId(), productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product inventory not found in the requested branch"
                ));
        Product product = inventory.getProduct();
        if (inventory.getBranch() == null
                || !branch.getId().equals(inventory.getBranch().getId())
                || product == null
                || !productId.equals(product.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product inventory does not match the requested branch and product"
            );
        }

        if (referenceId != null) {
            ProductInventoryTransaction existing = productTransactionRepository
                    .findByBranchIdAndProductIdAndReferenceTypeAndReferenceId(
                            branch.getId(),
                            productId,
                            referenceType,
                            referenceId
                    )
                    .orElse(null);
            if (existing != null) {
                if (existing.getTransactionType() == transactionType
                        && existing.getQuantity() == quantity
                        && Objects.equals(existing.getReason(), reason)) {
                    return existing;
                }
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "This product inventory reference was already used with a different payload"
                );
            }
        }

        if (!product.isActive()
                && transactionType != ProductInventoryTransactionType.STOCK_OUT) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Inactive products cannot receive stock or be adjusted"
            );
        }

        long previousStock = inventory.getQuantity();
        long newStock;
        try {
            newStock = direction > 0
                    ? Math.addExact(previousStock, quantity)
                    : Math.subtractExact(previousStock, quantity);
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Product stock exceeds the supported quantity range",
                    exception
            );
        }
        if (newStock < 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient product stock");
        }

        inventory.updateQuantity(newStock);
        productInventoryRepository.saveAndFlush(inventory);
        ProductInventoryTransaction movement = new ProductInventoryTransaction(
                branch,
                product,
                transactionType,
                quantity,
                previousStock,
                newStock,
                referenceType,
                referenceId,
                reason,
                user
        );
        try {
            ProductInventoryTransaction saved =
                    productTransactionRepository.saveAndFlush(movement);
            entityManager.detach(saved);
            return productTransactionRepository.findById(saved.getId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Persisted product inventory movement could not be reloaded"
                    ));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product inventory movement conflicts with an existing reference",
                    exception
            );
        }
    }

    private static void validateProductReference(
            ProductInventoryReferenceType referenceType,
            Long referenceId
    ) {
        if (referenceType == null || referenceId == null || referenceId <= 0) {
            throw badRequest(
                    "Product stock-in and stock-out movements require a valid business reference"
            );
        }
    }

    private static String normalizeProductReason(String reason) {
        String normalizedReason = reason == null ? null : reason.strip();
        if (normalizedReason == null || normalizedReason.isEmpty()) {
            throw badRequest("A reason is required for product stock adjustments");
        }
        if (normalizedReason.length() > 1000) {
            throw badRequest("Reason cannot exceed 1000 characters");
        }
        return normalizedReason;
    }

    private InventoryTransaction applyMovement(
            Long branchId,
            Long materialId,
            BigDecimal quantity,
            InventoryTransactionType transactionType,
            InventoryReferenceType referenceType,
            Long referenceId,
            String reason,
            User user
    ) {
        return applyMovement(
                branchId,
                materialId,
                quantity,
                transactionType,
                referenceType,
                referenceId,
                reason,
                user,
                transactionType == InventoryTransactionType.STOCK_OUT ? -1 : 1
        );
    }

    private InventoryTransaction applyMovement(
            Long branchId,
            Long materialId,
            BigDecimal quantity,
            InventoryTransactionType transactionType,
            InventoryReferenceType referenceType,
            Long referenceId,
            String reason,
            User user,
            int direction
    ) {
        requirePositiveId(branchId, "Branch ID");
        requirePositiveId(materialId, "Material ID");
        validateDecimal(quantity, "Quantity");
        if (quantity.signum() <= 0) {
            throw badRequest("Quantity must be greater than zero");
        }

        Branch branch = accessibleBranch(user, branchId);
        Material material = materialRepository
                .findByIdAndBranchIdForUpdate(materialId, branch.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Material not found in the requested branch"
                ));
        if (material.getBranch() == null
                || !branch.getId().equals(material.getBranch().getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Material does not belong to the requested branch"
            );
        }

        if (transactionType == InventoryTransactionType.STOCK_IN
                && transactionRepository
                        .existsByReferenceTypeAndReferenceIdAndMaterialId(
                                referenceType,
                                referenceId,
                                materialId
                        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A stock-in movement already exists for this reference and material"
            );
        }

        BigDecimal previousStock = material.getStock();
        BigDecimal newStock = direction > 0
                ? previousStock.add(quantity)
                : previousStock.subtract(quantity);
        if (newStock.signum() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Insufficient stock"
            );
        }

        try {
            if (direction > 0) {
                material.increaseStock(quantity, user);
            } else {
                material.decreaseStock(quantity, user);
            }
        } catch (IllegalArgumentException exception) {
            throw badRequest(exception.getMessage(), exception);
        }

        if (material.getStock().compareTo(newStock) != 0) {
            throw new IllegalStateException(
                    "Material stock did not match the requested movement"
            );
        }

        materialRepository.saveAndFlush(material);

        InventoryTransaction transaction = new InventoryTransaction(
                branch,
                material,
                transactionType,
                quantity,
                previousStock,
                newStock,
                referenceType,
                referenceId,
                reason,
                user
        );
        try {
            InventoryTransaction saved = transactionRepository.saveAndFlush(transaction);
            entityManager.detach(saved);
            InventoryTransaction persisted = entityManager.find(
                    InventoryTransaction.class,
                    saved.getId()
            );
            if (persisted == null) {
                throw new IllegalStateException(
                        "Persisted inventory movement could not be reloaded"
                );
            }
            return persisted;
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Inventory movement conflicts with an existing reference",
                    exception
            );
        }
    }

    private User currentUser(String username) {
        return userRepository.findByUsername(username)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User not found or inactive"
                ));
    }

    private Branch accessibleBranch(User user, Long branchId) {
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
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Branch not found or inactive"
                ));
    }

    private static void requireManager(User user) {
        if (user.getRole() != Role.ADMIN
                && user.getRole() != Role.BRANCH_MANAGER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot manage inventory stock"
            );
        }
    }

    private static void validateReference(
            InventoryReferenceType referenceType,
            Long referenceId,
            boolean required
    ) {
        if (required && (referenceType == null || referenceId == null)) {
            throw badRequest("Stock-in movements require a reference type and ID");
        }
        if (referenceId != null && referenceType == null) {
            throw badRequest("A reference type is required when a reference ID is provided");
        }
        if (referenceId != null && referenceId <= 0) {
            throw badRequest("Reference ID must be greater than zero");
        }
    }

    private static void requirePositiveId(Long id, String fieldName) {
        if (id == null || id <= 0) {
            throw badRequest(fieldName + " must be greater than zero");
        }
    }

    private static void validateDecimal(BigDecimal value, String fieldName) {
        if (value == null
                || value.scale() > 3
                || value.precision() - value.scale() > 12) {
            throw badRequest(
                    fieldName + " exceeds the supported precision or scale"
            );
        }
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException badRequest(
            String message,
            Throwable cause
    ) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message, cause);
    }
}
