package com.naveen.flashcart.stock;

import java.util.List;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

/**
 * Keeps a fast stock counter per product in Redis, e.g. key "stock:1" = "100".
 *
 * The reserve step runs as a Lua script. Redis runs a script as one single step,
 * so two buyers can never both take the last unit at the same moment.
 */
@Service
public class StockService {

    private static final RedisScript<Long> RESERVE = new DefaultRedisScript<>(
            "local stock = tonumber(redis.call('GET', KEYS[1]) or '-1') "
                    + "local qty = tonumber(ARGV[1]) "
                    + "if stock < qty then return 0 end "
                    + "redis.call('DECRBY', KEYS[1], qty) "
                    + "return 1",
            Long.class);

    private final StringRedisTemplate redis;

    public StockService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** Takes {@code qty} units if enough are left. Returns false if sold out. */
    public boolean reserve(long productId, int qty) {
        Long result = redis.execute(RESERVE, List.of(key(productId)), String.valueOf(qty));
        return result != null && result == 1L;
    }

    /** Gives units back, for example when saving the order failed. */
    public void release(long productId, int qty) {
        redis.opsForValue().increment(key(productId), qty);
    }

    public void set(long productId, int stock) {
        redis.opsForValue().set(key(productId), String.valueOf(stock));
    }

    /** Current Redis counter, or null if this product has no counter yet. */
    public Integer get(long productId) {
        String value = redis.opsForValue().get(key(productId));
        return value == null ? null : Integer.valueOf(value);
    }

    private static String key(long productId) {
        return "stock:" + productId;
    }
}
