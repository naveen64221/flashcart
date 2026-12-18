package com.naveen.flashcart.product;

import com.naveen.flashcart.order.OrderRepository;
import com.naveen.flashcart.stock.StockService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/products")
public class ProductController {

    public record CreateProductRequest(@NotBlank String name, @Min(0) long priceCents, @Min(0) int stock) {}

    public record RestockRequest(@Min(0) int stock) {}

    /** dbStock and redisStock should always match. unitsSold + stock = starting stock. */
    public record ProductView(Long id, String name, long priceCents, int dbStock, Integer redisStock, long unitsSold) {}

    private final ProductRepository products;
    private final OrderRepository orders;
    private final StockService stock;

    public ProductController(ProductRepository products, OrderRepository orders, StockService stock) {
        this.products = products;
        this.orders = orders;
        this.stock = stock;
    }

    @GetMapping
    public List<ProductView> list() {
        return products.findAll().stream().map(this::view).toList();
    }

    @GetMapping("/{id}")
    public ProductView get(@PathVariable Long id) {
        return view(find(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductView create(@Valid @RequestBody CreateProductRequest request) {
        Product product = products.save(new Product(request.name(), request.priceCents(), request.stock()));
        stock.set(product.getId(), product.getStock());
        return view(product);
    }

    /** Resets stock, for example before running a new load test. */
    @PostMapping("/{id}/restock")
    @Transactional
    public ProductView restock(@PathVariable Long id, @Valid @RequestBody RestockRequest request) {
        Product product = find(id);
        product.setStock(request.stock());
        products.save(product);
        stock.set(id, request.stock());
        return view(product);
    }

    private Product find(Long id) {
        return products.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private ProductView view(Product p) {
        return new ProductView(p.getId(), p.getName(), p.getPriceCents(), p.getStock(),
                stock.get(p.getId()), orders.unitsSold(p.getId()));
    }
}
