package dev.linktracker.links;

import java.sql.Timestamp;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
public class StatsService {
  private final LinkService links;
  private final JdbcClient jdbc;

  public StatsService(LinkService links, JdbcClient jdbc) {
    this.links = links;
    this.jdbc = jdbc;
  }

  public record Day(LocalDate date, long clicks) {}

  public record Stats(UUID linkId, LocalDate from, LocalDate to, long total, List<Day> days) {}

  public Stats forLink(UUID id, UUID workspace, LocalDate from, LocalDate to) {
    links.require(id, workspace);
    long length = ChronoUnit.DAYS.between(from, to);
    if (length < 1 || length > 90)
      throw new IllegalArgumentException(
          "Select a range of 1 to 90 days; the end date is exclusive.");
    Map<LocalDate, Long> counts = new HashMap<>();
    jdbc.sql(
            "SELECT (occurred_at AT TIME ZONE 'UTC')::date AS day,count(*) AS clicks FROM click_events WHERE link_id=:id AND occurred_at >= :start AND occurred_at < :end GROUP BY day ORDER BY day")
        .param("id", id)
        .param("start", Timestamp.from(from.atStartOfDay(ZoneOffset.UTC).toInstant()))
        .param("end", Timestamp.from(to.atStartOfDay(ZoneOffset.UTC).toInstant()))
        .query(
            (rs, n) -> {
              counts.put(rs.getDate("day").toLocalDate(), rs.getLong("clicks"));
              return 0;
            })
        .list();
    List<Day> days =
        from.datesUntil(to).map(day -> new Day(day, counts.getOrDefault(day, 0L))).toList();
    return new Stats(id, from, to, days.stream().mapToLong(Day::clicks).sum(), days);
  }
}
