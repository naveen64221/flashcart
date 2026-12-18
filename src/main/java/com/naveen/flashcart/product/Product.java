package com.naveen.flashcart.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A product for sale. Stored in the "products" table in PostgreSQL. */
@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    /** Price in cents (49999 = $499.99). Whole numbers avoid rounding errors with money. */
    @Column(nullable = false)
    private long priceCents;

    /** Units left in the database. Redis keeps a fast copy of this number. */
    @Column(nullable = false)
    private int stock;

    protected Product() {
        // required by JPA
    }

    public Product(String name, long priceCents, int stock) {
        this.name = name;
        this.priceCents = priceCents;
        this.stock = stock;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public long getPriceCents() { return priceCents; }
    public int getStock() { return stock; }

    public void setStock(int stock) { this.stock = stock; }
}
