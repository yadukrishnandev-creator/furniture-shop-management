package com.furnitureshop.sales;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SalesFulfilmentItemRepository
        extends JpaRepository<SalesFulfilmentItem, Long> {

    List<SalesFulfilmentItem> findByFulfilmentIdOrderByIdAsc(Long fulfilmentId);
}
