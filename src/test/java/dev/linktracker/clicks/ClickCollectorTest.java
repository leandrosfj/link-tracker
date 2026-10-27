package dev.linktracker.clicks;

import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;

import dev.linktracker.config.AppProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.net.URI;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

class ClickCollectorTest {
  static class Store extends ClickStore {
    final Set<Event> events = new LinkedHashSet<>();
    boolean unavailable;
    boolean transactionUnavailable;

    Store() {
      super(null);
    }

    @Override
    public void save(List<Event> batch) {
      if (transactionUnavailable)
        throw new org.springframework.transaction.CannotCreateTransactionException(
            "synthetic transaction outage");
      if (unavailable) throw new DataAccessResourceFailureException("synthetic outage");
      events.addAll(batch);
    }
  }

  AppProperties properties(int capacity) {
    return new AppProperties(
        URI.create("http://localhost:8080"),
        Set.of("example.com"),
        "test-secret-at-least-thirty-two-bytes",
        false,
        "DemoLink2026!",
        capacity,
        1000,
        10,
        300);
  }

  @Test
  void overflowIsMeasuredWithoutBlockingRedirectThread() {
    var store = new Store();
    var meters = new SimpleMeterRegistry();
    var collector = new ClickCollector(store, properties(2), meters);
    collector.record(UUID.randomUUID());
    collector.record(UUID.randomUUID());
    collector.record(UUID.randomUUID());
    collector.flush();
    assertThat(store.events).hasSize(2);
    assertThat(meters.counter("link.click.dropped", "reason", "queue_full").count()).isEqualTo(1);
  }

  @Test
  void retriesRetainedBatchBeforeDrainingNewEvents() {
    var store = new Store();
    store.unavailable = true;
    var meters = new SimpleMeterRegistry();
    var collector = new ClickCollector(store, properties(2), meters);
    var first = UUID.randomUUID();
    collector.record(first);
    collector.flush();
    assertThat(store.events).isEmpty();
    collector.record(UUID.randomUUID());
    store.unavailable = false;
    await()
        .atMost(Duration.ofSeconds(3))
        .untilAsserted(
            () -> {
              collector.flush();
              assertThat(store.events).hasSize(2);
            });
    assertThat(store.events.iterator().next().linkId()).isEqualTo(first);
    assertThat(meters.counter("link.click.persisted").count()).isEqualTo(2);
  }

  @Test
  void permanentFailureEventuallyDropsAndMeasuresTheBatch() {
    var store = new Store();
    store.unavailable = true;
    var meters = new SimpleMeterRegistry();
    var collector = new ClickCollector(store, properties(2), meters);
    collector.record(UUID.randomUUID());
    await()
        .atMost(Duration.ofSeconds(3))
        .untilAsserted(
            () -> {
              collector.flush();
              assertThat(meters.counter("link.click.dropped", "reason", "retry_exhausted").count())
                  .isEqualTo(1);
            });
    assertThat(store.events).isEmpty();
  }

  @Test
  void transactionStartupFailureAlsoHasBoundedRetryAndDropTelemetry() {
    var store = new Store();
    store.transactionUnavailable = true;
    var meters = new SimpleMeterRegistry();
    var collector = new ClickCollector(store, properties(2), meters);
    collector.record(UUID.randomUUID());
    await()
        .atMost(Duration.ofSeconds(3))
        .untilAsserted(
            () -> {
              collector.flush();
              assertThat(meters.counter("link.click.dropped", "reason", "retry_exhausted").count())
                  .isEqualTo(1);
            });
    assertThat(store.events).isEmpty();
  }
}
