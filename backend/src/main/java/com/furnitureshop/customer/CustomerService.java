package com.furnitureshop.customer;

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

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final BranchRepository branchRepository;
    private final EntityManager entityManager;

    public CustomerService(
            CustomerRepository customerRepository,
            UserRepository userRepository,
            BranchRepository branchRepository,
            EntityManager entityManager
    ) {
        this.customerRepository = customerRepository;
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

    private Customer getAccessibleCustomer(
            User user,
            Long customerId
    ) {
        Customer customer = customerRepository
                .findByIdAndActiveTrue(customerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Customer not found"
                ));

        getAccessibleBranch(user, customer.getBranch().getId());
        return customer;
    }

    @Transactional
    public CustomerResponse createCustomer(
            CreateCustomerRequest request,
            String username
    ) {
        User currentUser = getCurrentUser(username);
        Branch branch = getAccessibleBranch(currentUser, request.branchId());
        String phone = request.phone().strip();

        if (customerRepository.existsByBranch_IdAndPhone(branch.getId(), phone)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A customer with this phone number already exists in this branch"
            );
        }

        Customer customer = new Customer(
                request.name().strip(),
                phone,
                normalizeEmail(request.email()),
                request.address().strip(),
                branch,
                currentUser
        );

        try {
            Customer savedCustomer = customerRepository.saveAndFlush(customer);
            entityManager.refresh(savedCustomer);
            return CustomerResponse.from(savedCustomer);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A customer with this phone number already exists in this branch",
                    exception
            );
        }
    }

    @Transactional
    public CustomerResponse updateCustomer(
            Long id,
            UpdateCustomerRequest request,
            String username
    ) {
        User currentUser = getCurrentUser(username);
        Customer customer = getAccessibleCustomer(currentUser, id);

        if (!customer.getVersion().equals(request.version())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Customer has been updated by another user"
            );
        }

        String phone = request.phone().strip();
        if (customerRepository.existsByBranch_IdAndPhoneAndIdNot(
                customer.getBranch().getId(),
                phone,
                id
        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A customer with this phone number already exists in this branch"
            );
        }

        customer.updateDetails(
                request.name().strip(),
                phone,
                normalizeEmail(request.email()),
                request.address().strip(),
                currentUser
        );

        try {
            Customer savedCustomer = customerRepository.saveAndFlush(customer);
            entityManager.refresh(savedCustomer);
            return CustomerResponse.from(savedCustomer);
        } catch (OptimisticLockingFailureException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Customer has been updated by another user",
                    exception
            );
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A customer with this phone number already exists in this branch",
                    exception
            );
        }
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> getCustomersByBranch(
            Long branchId,
            String username
    ) {
        User currentUser = getCurrentUser(username);
        Branch branch = getAccessibleBranch(currentUser, branchId);

        return customerRepository.findByBranch_IdAndActiveTrue(branch.getId())
                .stream()
                .map(CustomerResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomerById(
            Long id,
            Long branchId,
            String username
    ) {
        User currentUser = getCurrentUser(username);
        Branch branch = getAccessibleBranch(currentUser, branchId);
        Customer customer = customerRepository
                .findByIdAndBranch_IdAndActiveTrue(id, branch.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Customer not found"
                ));

        return CustomerResponse.from(customer);
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> searchCustomers(
            Long branchId,
            String keyword,
            String username
    ) {
        User currentUser = getCurrentUser(username);
        Branch branch = getAccessibleBranch(currentUser, branchId);
        if (keyword == null || keyword.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Search keyword is required"
            );
        }

        return customerRepository.searchActiveByBranchAndKeyword(
                        branch.getId(),
                        keyword.strip()
                )
                .stream()
                .map(CustomerResponse::from)
                .toList();
    }

    @Transactional
    public CustomerResponse deactivateCustomer(
            Long id,
            Long branchId,
            String username
    ) {
        User currentUser = getCurrentUser(username);
        if (currentUser.getRole() != Role.ADMIN &&
                currentUser.getRole() != Role.BRANCH_MANAGER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot deactivate customers"
            );
        }

        Branch branch = getAccessibleBranch(currentUser, branchId);
        Customer customer = customerRepository
                .findByIdAndBranch_IdAndActiveTrue(id, branch.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Customer not found"
                ));
        customer.deactivate(currentUser);

        try {
            Customer savedCustomer = customerRepository.saveAndFlush(customer);
            entityManager.refresh(savedCustomer);
            return CustomerResponse.from(savedCustomer);
        } catch (OptimisticLockingFailureException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Customer has been updated by another user",
                    exception
            );
        }
    }

    private String normalizeEmail(String email) {
        return email == null || email.isBlank() ? null : email.strip();
    }
}
