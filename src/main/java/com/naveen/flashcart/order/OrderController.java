package com.naveen.flashcart.order;

import com.naveen.flashcart.events.OrderEventPublisher;
import jakarta.validation.Valid;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/orders")
public class OrderController {

    public record OrderResponse(Long id, Long productId, int quantity, long totalCents, Instant createdAt) {
        static OrderResponse from(Order o) {
            return new OrderResponse(o.getId(), o.getProductId(), o.getQuantity(), o.getTotalCents(), o.getCreatedAt());
        }
    }

    private final OrderService orderService;
    private final OrderRepository orders;
    private final OrderEventPublisher events;

    public OrderController(OrderService orderService, OrderRepository orders, OrderEventPublisher events) {
        this.orderService = orderService;
        this.orders = orders;
        this.events = events;
    }

    /** Place an order. 201 = success, 409 = sold out, 400 = bad input, 404 = unknown product. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse place(@Valid @RequestBody OrderRequest request) {
        Order order = orderService.placeOrder(request.productId(), request.quantity());
        // Published after the database transaction has committed,
        // so other systems never hear about an order that was rolled back.
        events.orderPlaced(order);
        return OrderResponse.from(order);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable Long id) {
        return orders.findById(id)
                .map(OrderResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }
}
