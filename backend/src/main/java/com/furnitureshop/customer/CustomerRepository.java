package com.furnitureshop.customer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    List<Customer> findByBranch_IdAndActiveTrue(Long branchId);

    Optional<Customer> findByIdAndBranch_IdAndActiveTrue(
            Long id,
            Long branchId
    );

    Optional<Customer> findByIdAndActiveTrue(Long id);

    boolean existsByBranch_IdAndPhone(Long branchId, String phone);

    boolean existsByBranch_IdAndPhoneAndIdNot(
            Long branchId,
            String phone,
            Long id
    );

    @Query("""
            select customer
            from Customer customer
            where customer.branch.id = :branchId
              and customer.active = true
              and (
                  lower(customer.name) like lower(concat('%', :keyword, '%'))
                  or lower(customer.phone) like lower(concat('%', :keyword, '%'))
              )
            """)
    List<Customer> searchActiveByBranchAndKeyword(
            @Param("branchId") Long branchId,
            @Param("keyword") String keyword
    );
}
