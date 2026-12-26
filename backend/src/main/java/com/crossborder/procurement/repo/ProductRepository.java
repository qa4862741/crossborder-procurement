package com.crossborder.procurement.repo;

import com.crossborder.procurement.domain.Product;
import com.crossborder.procurement.domain.enums.ProductStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findByIdAndStatus(Long id, ProductStatus status);

    @Query("""
            select p from Product p
            where (:status is null or p.status = :status)
              and (:category is null or p.category = :category)
              and (:q is null
                   or lower(p.name) like lower(concat('%', cast(:q as string), '%'))
                   or lower(p.brand) like lower(concat('%', cast(:q as string), '%'))
                   or lower(p.sku) like lower(concat('%', cast(:q as string), '%'))
                   or lower(p.category) like lower(concat('%', cast(:q as string), '%')))
            order by p.publishedAt desc, p.id desc
            """)
    Page<Product> search(@Param("status") ProductStatus status,
                         @Param("q") String q,
                         @Param("category") String category,
                         Pageable pageable);

    @Query("""
            select distinct p.category from Product p
            where p.status = com.crossborder.procurement.domain.enums.ProductStatus.PUBLISHED
            order by p.category
            """)
    List<String> findPublishedCategories();

    long countByStatus(ProductStatus status);
}
