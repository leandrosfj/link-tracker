package dev.linktracker.links;

import static org.assertj.core.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DestinationPolicyTest {
  private final DestinationPolicy policy = new DestinationPolicy(Set.of("example.com"));

  @Test
  void preservesQueryAndFragmentAndReplacesAllUtmCopies() {
    assertThat(
            policy.build(
                "https://example.com/products?offer=a%20b&utm_source=old&utm_source=again&lang=pt#details",
                "email", "newsletter", "autumn launch"))
        .isEqualTo(
            "https://example.com/products?offer=a%20b&lang=pt&utm_source=email&utm_medium=newsletter&utm_campaign=autumn%20launch#details");
  }

  @Test
  void encodesQueryDelimitersInValues() {
    assertThat(policy.build("https://example.com/", "a&b", "c+d", "ação / #1"))
        .isEqualTo(
            "https://example.com/?utm_source=a%26b&utm_medium=c%2Bd&utm_campaign=a%C3%A7%C3%A3o%20%2F%20%231");
  }

  @Test
  void allowsCaseInsensitiveExactHostname() {
    assertThatCode(() -> policy.validate("https://EXAMPLE.COM/path")).doesNotThrowAnyException();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "http://example.com",
        "https://example.com.evil.test",
        "https://sub.example.com",
        "https://user:pass@example.com",
        "javascript:alert(1)",
        "https://example.com:8443/path",
        "https://example.com./",
        "https://example.com/%0d%0aX:yes",
        "//example.com/path",
        "https://example.com/path\\evil"
      })
  void rejectsUnapprovedOrAmbiguousDestinations(String url) {
    assertThatIllegalArgumentException().isThrownBy(() -> policy.validate(url));
  }

  @Test
  void rejectsEncodedUtmDuplicates() {
    assertThat(
            policy.build(
                "https://example.com/?%75tm_source=old&item=2", "email", "newsletter", "launch"))
        .isEqualTo(
            "https://example.com/?item=2&utm_source=email&utm_medium=newsletter&utm_campaign=launch");
  }
}
