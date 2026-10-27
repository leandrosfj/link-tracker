package dev.linktracker.clicks;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class ClickStore {
  public record Event(UUID eventId, UUID linkId, Instant occurredAt) {}

  private final JdbcTemplate jdbc;

  public ClickStore(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Transactional
  public void save(List<Event> events) {
    jdbc.batchUpdate(
        "INSERT INTO click_events(event_id,link_id,occurred_at) VALUES(?,?,?) ON CONFLICT(event_id) DO NOTHING",
        events,
        200,
        (statement, event) -> {
          statement.setObject(1, event.eventId());
          statement.setObject(2, event.linkId());
          statement.setTimestamp(3, Timestamp.from(event.occurredAt()));
        });
  }
}
