package dev.linktracker.links;

import dev.linktracker.config.AppProperties;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class DestinationPolicy {
  private static final Set<String> UTM_KEYS = Set.of("utm_source", "utm_medium", "utm_campaign");
  private final Set<String> hosts;

  @org.springframework.beans.factory.annotation.Autowired
  public DestinationPolicy(AppProperties properties) {
    this(properties.allowedHosts());
  }

  public DestinationPolicy(Set<String> hosts) {
    this.hosts =
        hosts.stream().map(h -> h.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
  }

  public void validate(String destination) {
    try {
      if (destination == null
          || destination.length() > 4096
          || destination.chars().anyMatch(c -> c < 32 || c == 127)
          || destination.contains("\\")
          || destination.toLowerCase(Locale.ROOT).matches(".*%(0a|0d|00).*"))
        throw new IllegalArgumentException();
      URI uri = new URI(destination);
      if (!"https".equalsIgnoreCase(uri.getScheme())
          || uri.getRawUserInfo() != null
          || uri.getHost() == null
          || !hosts.contains(uri.getHost().toLowerCase(Locale.ROOT))
          || (uri.getPort() != -1 && uri.getPort() != 443)) throw new IllegalArgumentException();
    } catch (URISyntaxException | IllegalArgumentException e) {
      throw new IllegalArgumentException(
          "Use an HTTPS destination on an allowed host, without credentials or a custom port.");
    }
  }

  public String build(String destination, String source, String medium, String campaign) {
    validate(destination);
    URI uri = URI.create(URI.create(destination).toASCIIString());
    String existing =
        uri.getRawQuery() == null
            ? ""
            : Arrays.stream(uri.getRawQuery().split("&"))
                .filter(part -> !part.isEmpty())
                .filter(
                    part ->
                        !UTM_KEYS.contains(
                            URLDecoder.decode(part.split("=", 2)[0], StandardCharsets.UTF_8)))
                .collect(Collectors.joining("&"));
    String raw = uri.toASCIIString();
    int hash = raw.indexOf('#');
    if (hash >= 0) raw = raw.substring(0, hash);
    int question = raw.indexOf('?');
    if (question >= 0) raw = raw.substring(0, question);
    return raw
        + "?"
        + (existing.isEmpty() ? "" : existing + "&")
        + "utm_source="
        + encode(source)
        + "&utm_medium="
        + encode(medium)
        + "&utm_campaign="
        + encode(campaign)
        + (uri.getRawFragment() == null ? "" : "#" + uri.getRawFragment());
  }

  private String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
  }
}
