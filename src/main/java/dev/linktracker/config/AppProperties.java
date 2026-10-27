package dev.linktracker.config;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(
    URI publicUrl,
    Set<String> allowedHosts,
    String jwtSecret,
    boolean secureCookies,
    String demoPassword,
    int clickCapacity,
    long clickFlushMs,
    int loginLimit,
    int redirectLimit) {
  public AppProperties {
    if (publicUrl == null
        || publicUrl.getHost() == null
        || !("http".equals(publicUrl.getScheme()) || "https".equals(publicUrl.getScheme()))
        || publicUrl.getRawUserInfo() != null
        || publicUrl.getRawQuery() != null
        || publicUrl.getRawFragment() != null
        || !(publicUrl.getPath().isEmpty() || publicUrl.getPath().equals("/")))
      throw new IllegalArgumentException("PUBLIC_URL must be an HTTP(S) origin.");
    if (allowedHosts == null || allowedHosts.isEmpty())
      throw new IllegalArgumentException("ALLOWED_HOSTS is required.");
    if (jwtSecret == null || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32)
      throw new IllegalArgumentException("JWT_SECRET must contain at least 32 bytes.");
    if (clickCapacity < 1
        || clickCapacity > 1000000
        || clickFlushMs < 100
        || clickFlushMs > 60000
        || loginLimit < 1
        || loginLimit > 10000
        || redirectLimit < 1
        || redirectLimit > 100000)
      throw new IllegalArgumentException("Application limits are outside supported bounds.");
  }
}
