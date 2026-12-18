package com.naveen.flashcart.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.naveen.flashcart.product.Product;
import com.naveen.flashcart.product.ProductRepository;
import com.naveen.flashcart.stock.StockService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

/**
 * Unit tests for the order rules. Redis and the database are replaced with mocks,
 * so these tests run in milliseconds with nothing else running.
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock ProductRepository products;
    @Mock OrderRepository orders;
    @Mock StockService stock;
    @InjectMocks OrderService service;

    private final Product phone = new Product("Flash Phone X", 49_999, 100);

    @Test
    void placesOrderWhenStockIsAvailable() {
        when(products.findById(1L)).thenReturn(Optional.of(phone));
        when(stock.reserve(1L, 2)).thenReturn(true);
        when(products.decrementStock(1L, 2)).thenReturn(1);
        when(orders.save(any(Order.class))).thenAnswer(call -> call.getArgument(0));

        Order order = service.placeOrder(1L, 2);

        assertThat(order.getQuantity()).isEqualTo(2);
        assertThat(order.getTotalCents()).isEqualTo(99_998);
        verify(stock, never()).release(1L, 2);
    }

    @Test
    void rejectsOrderWhenRedisSaysSoldOut() {
        when(products.findById(1L)).thenReturn(Optional.of(phone));
        when(stock.reserve(1L, 1)).thenReturn(false);

        assertThatThrownBy(() -> service.placeOrder(1L, 1)).isInstanceOf(SoldOutException.class);
        verify(products, never()).decrementStock(any(), anyInt());
        verify(orders, never()).save(any());
    }

    @Test
    void givesStockBackWhenDatabaseRejectsTheOrder() {
        when(products.findById(1L)).thenReturn(Optional.of(phone));
        when(stock.reserve(1L, 1)).thenReturn(true);
        when(products.decrementStock(1L, 1)).thenReturn(0);

        assertThatThrownBy(() -> service.placeOrder(1L, 1)).isInstanceOf(SoldOutException.class);
        verify(stock).release(1L, 1);
        verify(orders, never()).save(any());
    }

    @Test
    void givesStockBackWhenSavingTheOrderFails() {
        when(products.findById(1L)).thenReturn(Optional.of(phone));
        when(stock.reserve(1L, 1)).thenReturn(true);
        when(products.decrementStock(1L, 1)).thenReturn(1);
        when(orders.save(any(Order.class))).thenThrow(new IllegalStateException("database down"));

        assertThatThrownBy(() -> service.placeOrder(1L, 1)).isInstanceOf(IllegalStateException.class);
        verify(stock).release(1L, 1);
    }

    @Test
    void returnsNotFoundForUnknownProduct() {
        when(products.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.placeOrder(99L, 1)).isInstanceOf(ResponseStatusException.class);
        verify(stock, never()).reserve(99L, 1);
    }
}
