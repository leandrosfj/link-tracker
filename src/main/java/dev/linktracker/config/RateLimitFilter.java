package dev.linktracker.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bucket;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.web.filter.OncePerRequestFilter;

public class RateLimitFilter extends OncePerRequestFilter {
  private final Cache<String, Bucket> buckets =
      Caffeine.newBuilder().maximumSize(10000).expireAfterAccess(Duration.ofMinutes(2)).build();
  private final AppProperties properties;
  private final Counter rejected;

  public RateLimitFilter(AppProperties properties, MeterRegistry meters) {
    this.properties = properties;
    this.rejected = meters.counter("requests.rate_limited");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String path =
        org.springframework.web.util.UrlPathHelper.defaultInstance.getPathWithinApplication(
            request);
    boolean login = path.equals("/api/auth/login") && request.getMethod().equals("POST");
    boolean redirect =
        (request.getMethod().equals("GET") || request.getMethod().equals("HEAD"))
            && path.matches("/[A-Za-z0-9]{8}")
            && !path.equals("/actuator");
    if (login || redirect) {
      int limit = login ? properties.loginLimit() : properties.redirectLimit();
      String key = (login ? "login:" : "redirect:") + request.getRemoteAddr();
      Bucket bucket =
          buckets.get(
              key,
              k ->
                  Bucket.builder()
                      .addLimit(b -> b.capacity(limit).refillGreedy(limit, Duration.ofMinutes(1)))
                      .build());
      if (!bucket.tryConsume(1)) {
        rejected.increment();
        response.setStatus(429);
        response.setHeader("Retry-After", "60");
        response.setContentType("application/problem+json");
        response
            .getWriter()
            .write(
                "{\"title\":\"Too many requests\",\"status\":429,\"detail\":\"Please wait before trying again.\"}");
        return;
      }
    }
    if (request.getContentLengthLong() > 16384) {
      response.setStatus(413);
      response.setContentType("application/problem+json");
      response.getWriter().write("{\"title\":\"Request too large\",\"status\":413}");
      return;
    }
    chain.doFilter(request, response);
  }
}
