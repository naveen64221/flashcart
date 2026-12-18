package com.naveen.flashcart.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Tests the mapping logic without calling the real DummyJSON API. */
class CatalogSearchControllerTest {

    @Test
    void convertsPriceToCentsAndKeepsDetails() {
        var item = CatalogSearchController.toItem(new CatalogSearchController.DummyProduct(
                121, "iPhone 13 Pro", "Apple", "smartphones", 1099.99, "https://cdn.example/iphone.png"));

        assertThat(item.name()).isEqualTo("iPhone 13 Pro");
        assertThat(item.brand()).isEqualTo("Apple");
        assertThat(item.priceCents()).isEqualTo(109_999);
        assertThat(item.imageUrl()).isEqualTo("https://cdn.example/iphone.png");
    }

    @Test
    void roundsAwayFloatingPointErrors() {
        // 0.29 * 100 is 28.999999999999996 in floating point; rounding must give 29 cents.
        var item = CatalogSearchController.toItem(new CatalogSearchController.DummyProduct(
                1, "Lip Balm", null, "beauty", 0.29, null));

        assertThat(item.priceCents()).isEqualTo(29);
    }

    @Test
    void emptySearchReturnsNothingWithoutCallingTheApi() {
        assertThat(new CatalogSearchController().search("   ")).isEmpty();
    }
}
