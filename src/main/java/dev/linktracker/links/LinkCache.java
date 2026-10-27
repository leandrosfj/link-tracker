package dev.linktracker.links;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class LinkCache {
  private static final Logger log = LoggerFactory.getLogger(LinkCache.class);
  private final StringRedisTemplate redis;
  private final ObjectMapper json;
  private final MeterRegistry meters;

  public LinkCache(StringRedisTemplate redis, ObjectMapper json, MeterRegistry meters) {
    this.redis = redis;
    this.json = json;
    this.meters = meters;
  }

  public Optional<LinkRecord> get(String code) {
    try {
      String value = redis.opsForValue().get("links:" + code);
      if (value != null) {
        var link = json.readValue(value, LinkRecord.class);
        if (link != null && code.equals(link.code())) {
          meters.counter("link.cache.hits").increment();
          return Optional.of(link);
        }
      }
      meters.counter("link.cache.misses").increment();
    } catch (DataAccessException | JsonProcessingException e) {
      failure("read");
    }
    return Optional.empty();
  }

  public void put(LinkRecord link) {
    try {
      redis
          .opsForValue()
          .set("links:" + link.code(), json.writeValueAsString(link), Duration.ofSeconds(5));
    } catch (DataAccessException | JsonProcessingException e) {
      failure("write");
    }
  }

  public void evict(String code) {
    try {
      redis.delete("links:" + code);
    } catch (DataAccessException e) {
      failure("invalidate");
    }
  }

  private void failure(String operation) {
    meters.counter("link.cache.failures", "operation", operation).increment();
    log.warn("optional_cache_unavailable operation={}", operation);
  }
}
