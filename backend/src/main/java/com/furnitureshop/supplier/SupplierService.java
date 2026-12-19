package com.furnitureshop.supplier;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.branch.BranchRepository;
import com.furnitureshop.user.Role;
import com.furnitureshop.user.User;
import com.furnitureshop.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final UserRepository userRepository;
    private final BranchRepository branchRepository;
    private final EntityManager entityManager;

    public SupplierService(
            SupplierRepository supplierRepository,
            UserRepository userRepository,
            BranchRepository branchRepository,
            EntityManager entityManager
    ) {
        this.supplierRepository = supplierRepository;
        this.userRepository = userRepository;
        this.branchRepository = branchRepository;
        this.entityManager = entityManager;
    }

    private User getCurrentUser(String username) {
        return userRepository.findByUsername(username)
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User not found or inactive"
                ));
    }

    private Branch getAccessibleBranch(User user, Long branchId) {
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

    private Supplier getAccessibleSupplier(User user, Long supplierId) {
        Supplier supplier = supplierRepository.findByIdAndActiveTrue(supplierId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Supplier not found"
                ));
        getAccessibleBranch(user, supplier.getBranch().getId());
        return supplier;
    }

    @Transactional(readOnly = true)
    public List<SupplierResponse> getSuppliers(
            Long branchId,
            String username
    ) {
        User currentUser = getCurrentUser(username);
        Branch branch = getAccessibleBranch(currentUser, branchId);

        return supplierRepository.findByBranch_IdAndActiveTrue(branch.getId())
                .stream()
                .map(SupplierResponse::from)
                .toList();
    }

    @Transactional
    public SupplierResponse createSupplier(
            CreateSupplierRequest request,
            String username
    ) {
        User currentUser = getCurrentUser(username);
        Branch branch = getAccessibleBranch(currentUser, request.branchId());
        Supplier supplier = new Supplier(
                request.name().strip(),
                request.contactPerson().strip(),
                request.phone().strip(),
                normalizeEmail(request.email()),
                request.address().strip(),
                branch,
                currentUser
        );

        Supplier savedSupplier = supplierRepository.saveAndFlush(supplier);
        entityManager.refresh(savedSupplier);
        return SupplierResponse.from(savedSupplier);
    }

    @Transactional(readOnly = true)
    public SupplierResponse getSupplierById(Long id, String username) {
        User currentUser = getCurrentUser(username);
        return SupplierResponse.from(getAccessibleSupplier(currentUser, id));
    }

    @Transactional
    public SupplierResponse updateSupplier(
            Long id,
            UpdateSupplierRequest request,
            String username
    ) {
        User currentUser = getCurrentUser(username);
        Supplier supplier = getAccessibleSupplier(currentUser, id);

        if (!supplier.getVersion().equals(request.version())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Supplier has been updated by another user"
            );
        }

        supplier.updateDetails(
                request.name().strip(),
                request.contactPerson().strip(),
                request.phone().strip(),
                normalizeEmail(request.email()),
                request.address().strip(),
                currentUser
        );

        try {
            Supplier savedSupplier = supplierRepository.saveAndFlush(supplier);
            entityManager.refresh(savedSupplier);
            return SupplierResponse.from(savedSupplier);
        } catch (OptimisticLockingFailureException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Supplier has been updated by another user",
                    exception
            );
        }
    }

    @Transactional
    public void deleteSupplier(Long id, String username) {
        User currentUser = getCurrentUser(username);
        if (currentUser.getRole() != Role.ADMIN &&
                currentUser.getRole() != Role.BRANCH_MANAGER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot delete suppliers"
            );
        }

        Supplier supplier = getAccessibleSupplier(currentUser, id);
        supplier.deactivate(currentUser);

        try {
            supplierRepository.saveAndFlush(supplier);
        } catch (OptimisticLockingFailureException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Supplier has been updated by another user",
                    exception
            );
        }
    }

    private String normalizeEmail(String email) {
        return email == null || email.isBlank() ? null : email.strip();
    }
}
