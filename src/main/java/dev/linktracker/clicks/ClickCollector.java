package dev.linktracker.clicks;

import dev.linktracker.clicks.ClickStore.Event;
import dev.linktracker.config.AppProperties;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PreDestroy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ClickCollector {
  private static final Logger log = LoggerFactory.getLogger(ClickCollector.class);
  private final ClickStore store;
  private final MeterRegistry meters;
  private final ArrayBlockingQueue<Event> queue;
  private List<Event> pending = new ArrayList<>();
  private int failures;
  private long retryAfter;

  public ClickCollector(ClickStore store, AppProperties p, MeterRegistry meters) {
    this.store = store;
    this.meters = meters;
    this.queue = new ArrayBlockingQueue<>(p.clickCapacity());
    meters.gauge("link.click.queued", queue, ArrayBlockingQueue::size);
  }

  public void record(UUID linkId) {
    if (!queue.offer(new Event(UUID.randomUUID(), linkId, Instant.now()))) {
      meters.counter("link.click.dropped", "reason", "queue_full").increment();
      log.warn("click_event_dropped reason=queue_full");
    }
  }

  @Scheduled(fixedDelayString = "${app.click-flush-ms}")
  public synchronized void flush() {
    if (System.nanoTime() < retryAfter) return;
    if (pending.isEmpty()) queue.drainTo(pending, 200);
    if (pending.isEmpty()) return;
    try {
      store.save(List.copyOf(pending));
      meters.counter("link.click.persisted").increment(pending.size());
      pending.clear();
      failures = 0;
      retryAfter = 0;
    } catch (DataAccessException | org.springframework.transaction.TransactionException error) {
      failures++;
      meters.counter("link.click.write_failures").increment();
      if (failures >= 3) {
        meters.counter("link.click.dropped", "reason", "retry_exhausted").increment(pending.size());
        log.warn("click_batch_dropped size={} reason=retry_exhausted", pending.size());
        pending.clear();
        failures = 0;
        retryAfter = 0;
      } else {
        retryAfter = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(250L << (failures - 1));
        log.warn("click_batch_retry attempt={} size={}", failures, pending.size());
      }
    }
  }

  @PreDestroy
  public void close() {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    while (System.nanoTime() < deadline) {
      synchronized (this) {
        if (queue.isEmpty() && pending.isEmpty()) return;
      }
      flush();
      try {
        Thread.sleep(50);
      } catch (InterruptedException error) {
        Thread.currentThread().interrupt();
        return;
      }
    }
    int remaining;
    synchronized (this) {
      remaining = queue.size() + pending.size();
    }
    if (remaining > 0) {
      meters.counter("link.click.dropped", "reason", "shutdown_timeout").increment(remaining);
      log.warn("click_shutdown_incomplete remaining={}", remaining);
    }
  }
}
