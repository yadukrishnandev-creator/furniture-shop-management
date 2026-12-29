package com.furnitureshop.sales;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SalesInvoiceSequenceRepository
        extends JpaRepository<SalesInvoiceSequence, SalesInvoiceSequenceId> {

    @Modifying
    @Query(
            value = """
                    INSERT INTO sales_invoice_sequences
                        (branch_id, fiscal_period, last_sequence, version)
                    VALUES (:branchId, :fiscalPeriod, 0, 0)
                    ON DUPLICATE KEY UPDATE
                        last_sequence = sales_invoice_sequences.last_sequence
                    """,
            nativeQuery = true
    )
    int ensureSequenceRow(
            @Param("branchId") Long branchId,
            @Param("fiscalPeriod") String fiscalPeriod
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select sequence from SalesInvoiceSequence sequence where sequence.id = :id")
    Optional<SalesInvoiceSequence> findByIdForUpdate(
            @Param("id") SalesInvoiceSequenceId id
    );
}
