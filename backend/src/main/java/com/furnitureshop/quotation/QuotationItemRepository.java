
package com.furnitureshop.quotation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuotationItemRepository
        extends JpaRepository<QuotationItem, Long> {

    List<QuotationItem> findByQuotationIdOrderByIdAsc(Long quotationId);

    List<QuotationItem> findByQuotationIdInOrderByIdAsc(
            List<Long> quotationIds
    );

    Optional<QuotationItem> findByIdAndQuotationId(
            Long id,
            Long quotationId
    );

    void deleteByIdAndQuotationId(Long id, Long quotationId);
}
