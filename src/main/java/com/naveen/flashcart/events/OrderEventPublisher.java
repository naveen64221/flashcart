package com.naveen.flashcart.events;

import com.naveen.flashcart.order.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Announces every new order on the Kafka topic "orders".
 * Other systems (like the sales data pipeline) listen to this topic,
 * so the order API stays fast and does not need to know about them.
 */
@Component
public class OrderEventPublisher {

    public static final String TOPIC = "orders";
    private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);

    private final KafkaTemplate<String, String> kafka;

    public OrderEventPublisher(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    public void orderPlaced(Order order) {
        String json = String.format(
                "{\"event\":\"OrderPlaced\",\"orderId\":%d,\"productId\":%d,\"quantity\":%d,\"totalCents\":%d,\"createdAt\":\"%s\"}",
                order.getId(), order.getProductId(), order.getQuantity(), order.getTotalCents(), order.getCreatedAt());
        try {
            // The key is the product id, so all events for one product stay in order.
            kafka.send(TOPIC, String.valueOf(order.getProductId()), json);
        } catch (RuntimeException e) {
            // The order is already saved, so we log the problem instead of failing the customer.
            log.warn("Could not publish OrderPlaced for order {}: {}", order.getId(), e.getMessage());
        }
    }
}
