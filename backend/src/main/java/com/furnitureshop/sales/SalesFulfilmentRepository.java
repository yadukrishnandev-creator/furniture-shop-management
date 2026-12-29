package com.furnitureshop.sales;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SalesFulfilmentRepository extends JpaRepository<SalesFulfilment, Long> {

    @EntityGraph(attributePaths = "fulfilledBy")
    Optional<SalesFulfilment> findBySalesOrderIdAndIdempotencyKey(
            Long salesOrderId,
            String idempotencyKey
    );

    @EntityGraph(attributePaths = "fulfilledBy")
    Optional<SalesFulfilment> findByIdAndSalesOrderId(Long id, Long salesOrderId);

    @EntityGraph(attributePaths = "fulfilledBy")
    List<SalesFulfilment> findBySalesOrderIdOrderByFulfilledAtAscIdAsc(Long salesOrderId);
}
