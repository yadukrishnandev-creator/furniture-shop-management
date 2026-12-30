package com.furnitureshop.product;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsBySkuIgnoreCase(String sku);

    // Checks active status directly from the database.
    boolean existsByIdAndActiveTrue(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select product from Product product where product.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select new com.furnitureshop.product.ProductResponse(
                product.id,
                product.sku,
                product.name,
                product.category,
                product.description,
                product.costPrice,
                product.sellingPrice,
                product.imageUrl,
                product.material,
                product.dimensions,
                product.active,
                product.createdAt,
                product.updatedAt,
                createdBy.username,
                updatedBy.username,
                product.version,
                :branchId,
                inventory.quantity
            )
            from Product product
            join product.createdBy createdBy
            join product.updatedBy updatedBy
            left join ProductBranchInventory inventory
                on inventory.product = product
                and inventory.branch.id = :branchId
            where (:search is null
                   or lower(product.sku) like lower(concat('%', :search, '%'))
                   or lower(product.name) like lower(concat('%', :search, '%'))
                   or lower(product.description) like lower(concat('%', :search, '%')))
              and (:category is null or product.category = :category)
            order by product.name, product.id
            """)
    List<ProductResponse> findProductResponses(
            @Param("branchId") Long branchId,
            @Param("search") String search,
            @Param("category") ProductCategory category
    );

    @Query("""
            select new com.furnitureshop.product.ProductResponse(
                product.id,
                product.sku,
                product.name,
                product.category,
                product.description,
                product.costPrice,
                product.sellingPrice,
                product.imageUrl,
                product.material,
                product.dimensions,
                product.active,
                product.createdAt,
                product.updatedAt,
                createdBy.username,
                updatedBy.username,
                product.version,
                :branchId,
                inventory.quantity
            )
            from Product product
            join product.createdBy createdBy
            join product.updatedBy updatedBy
            left join ProductBranchInventory inventory
                on inventory.product = product
                and inventory.branch.id = :branchId
            where product.id = :productId
            """)
    Optional<ProductResponse> findProductResponse(
            @Param("productId") Long productId,
            @Param("branchId") Long branchId
    );
}
