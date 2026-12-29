package com.furnitureshop.sales;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SalesOrderItemRepository extends JpaRepository<SalesOrderItem, Long> {

    List<SalesOrderItem> findBySalesOrderIdOrderByIdAsc(Long salesOrderId);

    List<SalesOrderItem> findBySalesOrderIdInOrderByIdAsc(List<Long> salesOrderIds);

    Optional<SalesOrderItem> findByIdAndSalesOrderId(Long id, Long salesOrderId);
}
