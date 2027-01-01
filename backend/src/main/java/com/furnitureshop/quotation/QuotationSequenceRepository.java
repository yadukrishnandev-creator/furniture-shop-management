
package com.furnitureshop.quotation;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface QuotationSequenceRepository
        extends JpaRepository<QuotationSequence, QuotationSequenceId> {

    @Modifying
    @Query(value = """
            INSERT IGNORE INTO quotation_sequences
                (branch_id, quotation_year, last_number)
            VALUES
                (:branchId, :quotationYear, 0)
            """, nativeQuery = true)
    void ensureSequenceRow(
            @Param("branchId") Long branchId,
            @Param("quotationYear") Integer quotationYear
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select sequence from QuotationSequence sequence
            where sequence.id = :id
            """)
    Optional<QuotationSequence> findByIdForUpdate(
            @Param("id") QuotationSequenceId id
    );
}
