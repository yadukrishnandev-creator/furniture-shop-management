package com.furnitureshop.sales;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SalesInvoiceItemRepository extends JpaRepository<SalesInvoiceItem, Long> {

    List<SalesInvoiceItem> findByInvoiceIdOrderByIdAsc(Long invoiceId);
}
