package com.naveen.flashcart.discovery;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * The parts of the Ticketmaster Discovery API response that FlashCart uses.
 * Ticketmaster returns many more fields; ignoreUnknown skips the rest.
 */
final class TicketmasterModels {

    private TicketmasterModels() {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(Embedded _embedded) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Embedded(List<Event> events) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Event(String id, String name, String url, List<Image> images, Dates dates, EventEmbedded _embedded) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Image(String url, Integer width, String ratio) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Dates(Start start) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Start(String localDate, String localTime) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record EventEmbedded(List<Venue> venues) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Venue(String name, City city) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record City(String name) {}
}
