package com.naveen.flashcart.order;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** What the customer sends: which product, and how many (1 to 5 per order in a flash sale). */
public record OrderRequest(
        @NotNull Long productId,
        @Min(1) @Max(5) int quantity) {
}
