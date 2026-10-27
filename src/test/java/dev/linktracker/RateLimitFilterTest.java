package dev.linktracker;

import static org.assertj.core.api.Assertions.*;

import dev.linktracker.config.AppProperties;
import dev.linktracker.config.RateLimitFilter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.net.URI;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;

class RateLimitFilterTest {
  @Test
  void limitsByRemoteAddressWithoutTrustingForwardedHeaders() throws Exception {
    var p =
        new AppProperties(
            URI.create("http://localhost:8080"),
            Set.of("example.com"),
            "test-secret-at-least-thirty-two-bytes",
            false,
            "DemoLink2026!",
            10,
            1000,
            2,
            3);
    var meters = new SimpleMeterRegistry();
    var filter = new RateLimitFilter(p, meters);
    for (int i = 0; i < 3; i++) {
      var request = new MockHttpServletRequest("POST", "/api/auth/login");
      request.setRemoteAddr("192.0.2.1");
      request.addHeader("X-Forwarded-For", "192.0.2." + (i + 10));
      var response = new MockHttpServletResponse();
      filter.doFilter(request, response, new MockFilterChain());
      assertThat(response.getStatus()).isEqualTo(i < 2 ? 200 : 429);
    }
    assertThat(meters.counter("requests.rate_limited").count()).isEqualTo(1);
  }
}
