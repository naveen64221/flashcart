package com.naveen.flashcart.order;

import com.naveen.flashcart.product.Product;
import com.naveen.flashcart.product.ProductRepository;
import com.naveen.flashcart.stock.StockService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * The heart of FlashCart: places an order without ever overselling.
 *
 * 1. Redis reserves the stock atomically (fast, handles thousands of buyers at once).
 * 2. PostgreSQL decrements stock with a guarded UPDATE (second safety net).
 * 3. The order is saved. If anything fails, the Redis reservation is given back.
 */
@Service
public class OrderService {

    private final ProductRepository products;
    private final OrderRepository orders;
    private final StockService stock;

    public OrderService(ProductRepository products, OrderRepository orders, StockService stock) {
        this.products = products;
        this.orders = orders;
        this.stock = stock;
    }

    @Transactional
    public Order placeOrder(Long productId, int quantity) {
        Product product = products.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));

        if (!stock.reserve(productId, quantity)) {
            throw new SoldOutException();
        }

        try {
            if (products.decrementStock(productId, quantity) == 0) {
                throw new SoldOutException();
            }
            return orders.save(new Order(productId, quantity, product.getPriceCents() * quantity));
        } catch (RuntimeException e) {
            stock.release(productId, quantity); // give the reserved units back
            throw e;
        }
    }
}
