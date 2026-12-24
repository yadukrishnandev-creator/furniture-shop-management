package com.furnitureshop.purchase;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.branch.BranchRepository;
import com.furnitureshop.material.Material;
import com.furnitureshop.material.MaterialRepository;
import com.furnitureshop.supplier.Supplier;
import com.furnitureshop.supplier.SupplierRepository;
import com.furnitureshop.user.Role;
import com.furnitureshop.user.User;
import com.furnitureshop.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class PurchaseService {

    private final PurchaseRepository purchaseRepository;
    private final PurchaseItemRepository purchaseItemRepository;
    private final SupplierRepository supplierRepository;
    private final MaterialRepository materialRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final EntityManager entityManager;

    public PurchaseService(
            PurchaseRepository purchaseRepository,
            PurchaseItemRepository purchaseItemRepository,
            SupplierRepository supplierRepository,
            MaterialRepository materialRepository,
            BranchRepository branchRepository,
            UserRepository userRepository,
            EntityManager entityManager
    ) {
        this.purchaseRepository = purchaseRepository;
        this.purchaseItemRepository = purchaseItemRepository;
        this.supplierRepository = supplierRepository;
        this.materialRepository = materialRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public PurchaseResponse create(CreatePurchaseRequest request, String username) {
        User user = currentUser(username);
        requireManager(user);
        Branch branch = accessibleBranch(user, request.branchId());
        Supplier supplier = supplierRepository
                .findByIdAndBranch_IdAndActiveTrue(request.supplierId(), branch.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Active supplier not found in this branch"
                ));

        Purchase purchase = new Purchase(
                branch,
                supplier,
                request.expectedDeliveryDate(),
                normalize(request.notes()),
                user
        );
        Purchase saved = purchaseRepository.saveAndFlush(purchase);
        entityManager.refresh(saved);
        return response(saved);
    }

    @Transactional(readOnly = true)
    public Page<PurchaseResponse> list(
            Long branchId,
            Pageable pageable,
            String username
    ) {
        User user = currentUser(username);
        if (user.getRole() == Role.ADMIN) {
            if (branchId == null) {
                return purchaseRepository.findAll(pageable)
                        .map(this::response);
            }
            Branch branch = accessibleBranch(user, branchId);
            return purchaseRepository.findAllByBranch_Id(branch.getId(), pageable)
                    .map(this::response);
        }

        if (user.getBranch() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User is not assigned to a branch"
            );
        }
        Long assignedBranchId = user.getBranch().getId();
        if (branchId != null && !assignedBranchId.equals(branchId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Access denied for this branch"
            );
        }
        Branch branch = accessibleBranch(user, assignedBranchId);
        return purchaseRepository.findAllByBranch_Id(branch.getId(), pageable)
                .map(this::response);
    }

    @Transactional(readOnly = true)
    public PurchaseResponse get(Long id, Long branchId, String username) {
        User user = currentUser(username);
        Purchase purchase = accessiblePurchase(user, id, branchId);
        return response(purchase);
    }

    @Transactional
    public PurchaseResponse update(
            Long id,
            UpdatePurchaseRequest request,
            String username
    ) {
        User user = currentUser(username);
        requireManager(user);
        Purchase purchase = lockAccessiblePurchase(user, id);
        checkVersion(purchase, request.version());
        try {
            Supplier supplier = request.supplierId() == null
                    ? purchase.getSupplier()
                    : supplierRepository
                            .findByIdAndBranch_IdAndActiveTrue(
                                    request.supplierId(),
                                    purchase.getBranch().getId()
                            )
                            .orElseThrow(() -> new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST,
                                    "Active supplier not found in this branch"
                            ));
            purchase.updateDraftDetails(
                    supplier,
                    request.expectedDeliveryDate(),
                    normalize(request.notes()),
                    user
            );
            purchaseRepository.flush();
        } catch (IllegalStateException exception) {
            throw conflict(exception.getMessage(), exception);
        }
        entityManager.refresh(purchase);
        return response(purchase);
    }

    @Transactional
    public PurchaseItemResponse addItem(
            Long id,
            AddPurchaseItemRequest request,
            String username
    ) {
        User user = currentUser(username);
        requireManager(user);
        Purchase purchase = lockAccessiblePurchase(user, id);
        requireDraft(purchase);

        Material material = materialRepository
                .findByIdAndBranch_Id(request.materialId(), purchase.getBranch().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Material not found in purchase branch"
                ));

        if (purchaseItemRepository.existsByPurchase_IdAndMaterial_Id(
                purchase.getId(),
                material.getId()
        )) {
            throw conflict("Material already exists in this purchase", null);
        }

        PurchaseItem item = new PurchaseItem(
                purchase,
                material,
                request.quantityOrdered(),
                request.unitCost()
        );
        try {
            PurchaseItem saved = purchaseItemRepository.saveAndFlush(item);
            purchase.recordDraftItemChange(user);
            purchaseRepository.flush();
            return PurchaseItemResponse.from(saved);
        } catch (DataIntegrityViolationException exception) {
            throw conflict(
                    "Purchase item violates a database constraint",
                    exception
            );
        }
    }

    @Transactional
    public PurchaseItemResponse updateItem(
            Long purchaseId,
            Long itemId,
            UpdatePurchaseItemRequest request,
            String username
    ) {
        User user = currentUser(username);
        requireManager(user);
        Purchase purchase = lockAccessiblePurchase(user, purchaseId);
        requireDraft(purchase);

        PurchaseItem item = purchaseItemRepository
                .findByIdAndPurchaseIdForUpdate(itemId, purchase.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Purchase item not found"
                ));
        if (!item.getVersion().equals(request.version())) {
            throw conflict("Purchase item has been updated by another user", null);
        }

        try {
            item.updateDraftDetails(
                    request.quantityOrdered(),
                    request.unitCost()
            );
            purchase.recordDraftItemChange(user);
            purchaseItemRepository.saveAndFlush(item);
            purchaseRepository.flush();
            return PurchaseItemResponse.from(item);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage(),
                    exception
            );
        } catch (OptimisticLockingFailureException exception) {
            throw conflict(
                    "Purchase item has been updated by another user",
                    exception
            );
        }
    }

    @Transactional
    public void deleteItem(
            Long purchaseId,
            Long itemId,
            Long version,
            String username
    ) {
        User user = currentUser(username);
        requireManager(user);
        Purchase purchase = lockAccessiblePurchase(user, purchaseId);
        requireDraft(purchase);

        PurchaseItem item = purchaseItemRepository
                .findByIdAndPurchaseIdForUpdate(itemId, purchase.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Purchase item not found"
                ));
        if (!item.getVersion().equals(version)) {
            throw conflict("Purchase item has been updated by another user", null);
        }

        try {
            purchase.recordDraftItemChange(user);
            purchaseItemRepository.delete(item);
            purchaseItemRepository.flush();
            purchaseRepository.flush();
        } catch (OptimisticLockingFailureException exception) {
            throw conflict(
                    "Purchase item has been updated by another user",
                    exception
            );
        }
    }

    @Transactional
    public PurchaseResponse placeOrder(Long id, String username) {
        User user = currentUser(username);
        requireManager(user);
        Purchase purchase = lockAccessiblePurchase(user, id);
        if (purchaseItemRepository.findByPurchase_IdOrderById(id).isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A purchase must contain at least one item before ordering"
            );
        }
        try {
            purchase.placeOrder(user);
            purchaseRepository.flush();
        } catch (IllegalStateException exception) {
            throw conflict(exception.getMessage(), exception);
        }
        entityManager.refresh(purchase);
        return response(purchase);
    }

    @Transactional
    public PurchaseResponse cancel(Long id, String username) {
        User user = currentUser(username);
        requireManager(user);
        Purchase purchase = lockAccessiblePurchase(user, id);
        try {
            purchase.cancel(user);
            purchaseRepository.flush();
        } catch (IllegalStateException exception) {
            throw conflict(exception.getMessage(), exception);
        }
        entityManager.refresh(purchase);
        return response(purchase);
    }

    Purchase lockAccessiblePurchase(User user, Long id) {
        Purchase purchase;
        if (user.getRole() == Role.ADMIN) {
            purchase = purchaseRepository.findByIdForUpdate(id)
                    .orElseThrow(() -> notFound(id));
        } else {
            if (user.getBranch() == null) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User is not assigned to a branch"
                );
            }
            Branch branch = accessibleBranch(user, user.getBranch().getId());
            purchase = purchaseRepository.findByIdAndBranchIdForUpdate(
                            id,
                            branch.getId()
                    )
                    .orElseThrow(() -> notFound(id));
        }
        return purchase;
    }

    Purchase accessiblePurchase(User user, Long id, Long branchId) {
        if (user.getRole() == Role.ADMIN) {
            if (branchId == null) {
                return purchaseRepository.findById(id).orElseThrow(() -> notFound(id));
            }
            Branch branch = accessibleBranch(user, branchId);
            return purchaseRepository.findByIdAndBranch_Id(id, branch.getId())
                    .orElseThrow(() -> notFound(id));
        }

        if (user.getBranch() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User is not assigned to a branch"
            );
        }
        Long assignedBranchId = user.getBranch().getId();
        if (branchId != null && !assignedBranchId.equals(branchId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Access denied for this branch"
            );
        }
        Branch branch = accessibleBranch(user, assignedBranchId);
        return purchaseRepository.findByIdAndBranch_Id(id, branch.getId())
                .orElseThrow(() -> notFound(id));
    }

    User currentUser(String username) {
        return userRepository.findByUsername(username)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User not found or inactive"
                ));
    }

    Branch accessibleBranch(User user, Long branchId) {
        if (user.getRole() != Role.ADMIN &&
                (user.getBranch() == null ||
                        !user.getBranch().getId().equals(branchId))) {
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

    static void requireManager(User user) {
        if (user.getRole() != Role.ADMIN &&
                user.getRole() != Role.BRANCH_MANAGER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot manage purchases"
            );
        }
    }

    static void requireDraft(Purchase purchase) {
        if (purchase.getStatus() != PurchaseStatus.DRAFT) {
            throw conflict("Only draft purchases can be modified", null);
        }
    }

    private PurchaseResponse response(Purchase purchase) {
        List<PurchaseItem> items = purchaseItemRepository
                .findByPurchase_IdOrderById(purchase.getId());
        return PurchaseResponse.from(purchase, items);
    }

    private static void checkVersion(Purchase purchase, Long version) {
        if (!purchase.getVersion().equals(version)) {
            throw conflict("Purchase has been updated by another user", null);
        }
    }

    static ResponseStatusException conflict(String message, Throwable cause) {
        return cause == null
                ? new ResponseStatusException(HttpStatus.CONFLICT, message)
                : new ResponseStatusException(HttpStatus.CONFLICT, message, cause);
    }

    static ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Purchase not found: " + id
        );
    }

    static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
