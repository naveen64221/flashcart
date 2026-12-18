package com.naveen.flashcart.config;

import com.naveen.flashcart.product.Product;
import com.naveen.flashcart.product.ProductRepository;
import com.naveen.flashcart.stock.StockService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Runs once when the app starts:
 * 1. Creates a demo product if the database is empty.
 * 2. Copies every product's stock from PostgreSQL into Redis,
 *    so the fast counter always starts from the true number.
 */
@Component
public class StartupStockLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StartupStockLoader.class);

    private final ProductRepository products;
    private final StockService stock;

    public StartupStockLoader(ProductRepository products, StockService stock) {
        this.products = products;
        this.stock = stock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (products.count() == 0) {
            products.save(new Product("Flash Phone X", 49_999, 100));
            log.info("Created demo product 'Flash Phone X' with 100 units");
        }
        for (Product p : products.findAll()) {
            stock.set(p.getId(), p.getStock());
            log.info("Loaded stock into Redis: product {} = {}", p.getId(), p.getStock());
        }
    }
}
