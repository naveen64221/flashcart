package com.naveen.flashcart.analytics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Serves the sales report built by the Python data pipeline (pipeline/pipeline.py).
 * The pipeline reads OrderPlaced events from Kafka and writes the "sales_minutely" table.
 */
@RestController
@RequestMapping("/analytics")
public class AnalyticsController {

    public record MinuteSales(String minute, long orders, long units, long revenueCents) {}

    public record Summary(long orders, long units, long revenueCents,
                          List<MinuteSales> perMinute, boolean pipelineConnected) {}

    private final JdbcTemplate jdbc;

    public AnalyticsController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/summary")
    public Summary summary() {
        try {
            List<MinuteSales> perMinute = new ArrayList<>(jdbc.query(
                    "select sale_minute, sum(orders) as o, sum(units) as u, sum(revenue_cents) as r "
                            + "from sales_minutely group by sale_minute order by sale_minute desc limit 30",
                    (rs, row) -> new MinuteSales(
                            rs.getString("sale_minute"), rs.getLong("o"), rs.getLong("u"), rs.getLong("r"))));
            Collections.reverse(perMinute); // oldest first, for the chart

            Summary totals = jdbc.queryForObject(
                    "select coalesce(sum(orders), 0) as o, coalesce(sum(units), 0) as u, "
                            + "coalesce(sum(revenue_cents), 0) as r from sales_minutely",
                    (rs, row) -> new Summary(rs.getLong("o"), rs.getLong("u"), rs.getLong("r"), List.of(), true));

            return new Summary(totals.orders(), totals.units(), totals.revenueCents(), perMinute, true);
        } catch (DataAccessException e) {
            // The table does not exist until the pipeline has run once.
            return new Summary(0, 0, 0, List.of(), false);
        }
    }
}
