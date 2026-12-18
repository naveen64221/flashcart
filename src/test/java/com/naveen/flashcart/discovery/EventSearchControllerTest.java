package com.naveen.flashcart.discovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

/** Tests the mapping logic without calling the real Ticketmaster API. */
class EventSearchControllerTest {

    private static TicketmasterModels.Event sampleEvent() {
        return new TicketmasterModels.Event(
                "vvG1",
                "Coldplay: Music of the Spheres",
                "https://www.ticketmaster.com/event/vvG1",
                List.of(
                        new TicketmasterModels.Image("small.jpg", 100, "3_2"),
                        new TicketmasterModels.Image("wide-640.jpg", 640, "16_9"),
                        new TicketmasterModels.Image("wide-2048.jpg", 2048, "16_9")),
                new TicketmasterModels.Dates(new TicketmasterModels.Start("2027-06-14", "19:30:00")),
                new TicketmasterModels.EventEmbedded(List.of(
                        new TicketmasterModels.Venue("Soldier Field", new TicketmasterModels.City("Chicago")))));
    }

    @Test
    void flattensATicketmasterEvent() {
        EventSearchController.EventResult r = EventSearchController.toResult(sampleEvent());

        assertThat(r.name()).isEqualTo("Coldplay: Music of the Spheres");
        assertThat(r.date()).isEqualTo("2027-06-14");
        assertThat(r.venue()).isEqualTo("Soldier Field");
        assertThat(r.city()).isEqualTo("Chicago");
        assertThat(r.imageUrl()).isEqualTo("wide-640.jpg");
    }

    @Test
    void handlesEventsWithMissingData() {
        TicketmasterModels.Event bare = new TicketmasterModels.Event("x", "Mystery Show", null, null, null, null);

        EventSearchController.EventResult r = EventSearchController.toResult(bare);

        assertThat(r.name()).isEqualTo("Mystery Show");
        assertThat(r.date()).isNull();
        assertThat(r.venue()).isNull();
        assertThat(r.imageUrl()).isNull();
    }

    @Test
    void refusesToSearchWithoutAnApiKey() {
        EventSearchController controller = new EventSearchController("");

        assertThatThrownBy(() -> controller.search("coldplay", "US"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("TICKETMASTER_API_KEY");
    }
}
