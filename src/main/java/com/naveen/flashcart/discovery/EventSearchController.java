package com.naveen.flashcart.discovery;

import java.util.Comparator;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Searches REAL upcoming events with the Ticketmaster Discovery API.
 *
 * The browser calls FlashCart, and FlashCart calls Ticketmaster. This keeps the API key
 * on the server: it is never sent to the browser or stored in the code.
 */
@RestController
@RequestMapping("/discovery")
public class EventSearchController {

    /** A simple, flat version of a Ticketmaster event for the frontend. */
    public record EventResult(String id, String name, String date, String venue,
                              String city, String imageUrl, String url) {}

    private final RestClient ticketmaster = RestClient.create("https://app.ticketmaster.com");
    private final String apiKey;

    public EventSearchController(@Value("${ticketmaster.api-key:}") String apiKey) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    @GetMapping("/events")
    public List<EventResult> search(@RequestParam String keyword,
                                    @RequestParam(defaultValue = "US") String countryCode) {
        if (apiKey.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Ticketmaster API key is not set. Start the backend with TICKETMASTER_API_KEY.");
        }
        if (keyword.isBlank()) {
            return List.of();
        }

        TicketmasterModels.Response response;
        try {
            response = ticketmaster.get()
                    .uri(uri -> uri.path("/discovery/v2/events.json")
                            .queryParam("keyword", keyword.trim())
                            .queryParam("countryCode", countryCode)
                            .queryParam("size", 12)
                            .queryParam("sort", "date,asc")
                            .queryParam("apikey", apiKey)
                            .build())
                    .retrieve()
                    .body(TicketmasterModels.Response.class);
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Ticketmaster request failed");
        }

        if (response == null || response._embedded() == null || response._embedded().events() == null) {
            return List.of(); // no events found
        }
        return response._embedded().events().stream().map(EventSearchController::toResult).toList();
    }

    /** Flattens Ticketmaster's nested event into the fields the UI needs. Safe with missing data. */
    static EventResult toResult(TicketmasterModels.Event e) {
        String date = (e.dates() != null && e.dates().start() != null) ? e.dates().start().localDate() : null;

        String venue = null;
        String city = null;
        if (e._embedded() != null && e._embedded().venues() != null && !e._embedded().venues().isEmpty()) {
            TicketmasterModels.Venue v = e._embedded().venues().get(0);
            venue = v.name();
            city = v.city() != null ? v.city().name() : null;
        }

        return new EventResult(e.id(), e.name(), date, venue, city, pickImage(e.images()), e.url());
    }

    /** Prefers a wide (16:9) image around 640px, which fits a card nicely. */
    static String pickImage(List<TicketmasterModels.Image> images) {
        if (images == null || images.isEmpty()) {
            return null;
        }
        return images.stream()
                .filter(i -> "16_9".equals(i.ratio()) && i.width() != null)
                .min(Comparator.comparingInt(i -> Math.abs(i.width() - 640)))
                .orElse(images.get(0))
                .url();
    }
}
