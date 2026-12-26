package com.furnitureshop.product;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.branch.BranchRepository;
import com.furnitureshop.user.Role;
import com.furnitureshop.user.User;
import com.furnitureshop.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductBranchInventoryRepository inventoryRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final EntityManager entityManager;

    public ProductService(
            ProductRepository productRepository,
            ProductBranchInventoryRepository inventoryRepository,
            BranchRepository branchRepository,
            UserRepository userRepository,
            EntityManager entityManager
    ) {
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> list(
            Long branchId,
            String search,
            ProductCategory category,
            String username
    ) {
        User user = currentUser(username);
        Long authorizedBranchId = authorizedBranchId(user, branchId);
        String normalizedSearch = search == null || search.isBlank()
                ? null
                : search.strip();
        return productRepository.findProductResponses(
                authorizedBranchId,
                normalizedSearch,
                category
        );
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long id, Long branchId, String username) {
        requirePositiveId(id, "Product ID");
        User user = currentUser(username);
        Long authorizedBranchId = authorizedBranchId(user, branchId);
        return productRepository.findProductResponse(id, authorizedBranchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request, String username) {
        User user = currentUser(username);
        requireAdmin(user);
        String sku = normalizeSku(request.sku());
        if (productRepository.existsBySkuIgnoreCase(sku)) {
            throw conflict("A product with this SKU already exists", null);
        }

        Product product = new Product(
                sku,
                request.name().strip(),
                request.category(),
                request.description().strip(),
                request.costPrice(),
                request.unitPrice(),
                normalize(request.imageUrl()),
                normalize(request.material()),
                normalize(request.dimensions()),
                request.active(),
                user
        );
        try {
            Product saved = productRepository.saveAndFlush(product);
            entityManager.refresh(saved);
            return productRepository.findProductResponse(saved.getId(), null)
                    .orElseThrow(() -> new IllegalStateException(
                            "Created product could not be reloaded"
                    ));
        } catch (DataIntegrityViolationException exception) {
            throw conflict("A product with this SKU already exists", exception);
        }
    }

    @Transactional
    public ProductResponse update(
            Long id,
            UpdateProductRequest request,
            String username
    ) {
        User user = currentUser(username);
        requireAdmin(user);
        Product product = productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> notFound(id));
        checkVersion(product, request.version());

        String sku = normalizeSku(request.sku());
        if (!product.getSku().equalsIgnoreCase(sku)
                && productRepository.existsBySkuIgnoreCase(sku)) {
            throw conflict("A product with this SKU already exists", null);
        }

        product.updateDetails(
                sku,
                request.name().strip(),
                request.category(),
                request.description().strip(),
                request.costPrice(),
                request.unitPrice(),
                normalize(request.imageUrl()),
                normalize(request.material()),
                normalize(request.dimensions()),
                request.active(),
                user
        );
        try {
            productRepository.saveAndFlush(product);
            entityManager.refresh(product);
            return productRepository.findProductResponse(id, null)
                    .orElseThrow(() -> notFound(id));
        } catch (OptimisticLockingFailureException exception) {
            throw conflict("Product has been updated by another user", exception);
        } catch (DataIntegrityViolationException exception) {
            throw conflict("A product with this SKU already exists", exception);
        }
    }

    @Transactional
    public ProductResponse setActive(
            Long id,
            ProductStatusRequest request,
            String username
    ) {
        User user = currentUser(username);
        requireAdmin(user);
        Product product = productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> notFound(id));
        checkVersion(product, request.version());
        product.updateDetails(
                product.getSku(),
                product.getName(),
                product.getCategory(),
                product.getDescription(),
                product.getCostPrice(),
                product.getSellingPrice(),
                product.getImageUrl(),
                product.getMaterial(),
                product.getDimensions(),
                request.active(),
                user
        );
        try {
            productRepository.saveAndFlush(product);
            entityManager.refresh(product);
            return productRepository.findProductResponse(id, null)
                    .orElseThrow(() -> notFound(id));
        } catch (OptimisticLockingFailureException exception) {
            throw conflict("Product has been updated by another user", exception);
        }
    }

    @Transactional
    public ProductBranchAssignmentResponse assignToBranch(
            Long productId,
            Long branchId,
            String username
    ) {
        User user = currentUser(username);
        requireAdmin(user);
        requirePositiveId(productId, "Product ID");
        requirePositiveId(branchId, "Branch ID");
        Branch branch = branchRepository.findById(branchId)
                .filter(Branch::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Branch not found or inactive"
                ));
        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> notFound(productId));

        ProductBranchInventoryId inventoryId =
                new ProductBranchInventoryId(branch.getId(), product.getId());
        if (inventoryRepository.existsById(inventoryId)) {
            throw conflict("Product is already assigned to this branch", null);
        }

        try {
            ProductBranchInventory saved = inventoryRepository.saveAndFlush(
                    new ProductBranchInventory(branch, product)
            );
            entityManager.refresh(saved);
            return ProductBranchAssignmentResponse.from(saved);
        } catch (DataIntegrityViolationException exception) {
            throw conflict("Product is already assigned to this branch", exception);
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

    private Long authorizedBranchId(User user, Long requestedBranchId) {
        if (user.getRole() == Role.ADMIN) {
            return requestedBranchId == null
                    ? null
                    : activeBranch(requestedBranchId).getId();
        }
        if (user.getBranch() == null || user.getBranch().getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User is not assigned to a branch"
            );
        }
        Long assignedBranchId = user.getBranch().getId();
        if (requestedBranchId != null && !assignedBranchId.equals(requestedBranchId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Access denied for this branch"
            );
        }
        return activeBranch(assignedBranchId).getId();
    }

    private Branch activeBranch(Long branchId) {
        requirePositiveId(branchId, "Branch ID");
        return branchRepository.findById(branchId)
                .filter(Branch::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Branch not found or inactive"
                ));
    }

    private static void requireAdmin(User user) {
        if (user.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only ADMIN can manage the shared product catalogue"
            );
        }
    }

    private static void checkVersion(Product product, Long version) {
        if (!Objects.equals(product.getVersion(), version)) {
            throw conflict("Product has been updated by another user", null);
        }
    }

    private static String normalizeSku(String sku) {
        return sku.strip().toUpperCase(java.util.Locale.ROOT);
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static void requirePositiveId(Long id, String fieldName) {
        if (id == null || id <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " must be greater than zero"
            );
        }
    }

    private static ResponseStatusException conflict(String message, Throwable cause) {
        return cause == null
                ? new ResponseStatusException(HttpStatus.CONFLICT, message)
                : new ResponseStatusException(HttpStatus.CONFLICT, message, cause);
    }

    private static ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Product not found: " + id
        );
    }
}
