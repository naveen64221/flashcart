package com.naveen.flashcart.catalog;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Searches a public product catalog (DummyJSON, https://dummyjson.com) so shoppers can find items
 * and turn any of them into a flash sale. No API key is needed.
 *
 * The browser calls FlashCart, and FlashCart calls DummyJSON. Keeping external calls on the
 * server means the frontend never depends on another company's API directly.
 */
@RestController
@RequestMapping("/catalog")
public class CatalogSearchController {

    /** A simple product for the frontend. Prices are in cents, like the rest of FlashCart. */
    public record CatalogItem(long id, String name, String brand, String category,
                              long priceCents, String imageUrl) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DummyResponse(List<DummyProduct> products) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DummyProduct(long id, String title, String brand, String category, double price, String thumbnail) {}

    private final RestClient dummyJson = RestClient.create("https://dummyjson.com");

    @GetMapping("/search")
    public List<CatalogItem> search(@RequestParam String q) {
        if (q.isBlank()) {
            return List.of();
        }
        DummyResponse response;
        try {
            response = dummyJson.get()
                    .uri(uri -> uri.path("/products/search")
                            .queryParam("q", q.trim())
                            .queryParam("limit", 12)
                            .build())
                    .retrieve()
                    .body(DummyResponse.class);
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Product catalog request failed");
        }
        if (response == null || response.products() == null) {
            return List.of();
        }
        return response.products().stream().map(CatalogSearchController::toItem).toList();
    }

    static CatalogItem toItem(DummyProduct p) {
        long cents = Math.round(p.price() * 100); // 9.99 -> 999
        return new CatalogItem(p.id(), p.title(), p.brand(), p.category(), cents, p.thumbnail());
    }
}
