package com.naveen.flashcart.order;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {

    /** Total units sold for a product. Used to prove there was no overselling. */
    @Query("select coalesce(sum(o.quantity), 0) from Order o where o.productId = :productId")
    long unitsSold(@Param("productId") Long productId);
}
