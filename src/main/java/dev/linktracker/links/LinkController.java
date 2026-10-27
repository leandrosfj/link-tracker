package dev.linktracker.links;

import dev.linktracker.auth.AccountRepository;
import dev.linktracker.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
public class LinkController {
  private final AccountRepository accounts;
  private final LinkRepository repository;
  private final LinkService links;
  private final String origin;
  private final dev.linktracker.clicks.ClickCollector clicks;
  private final StatsService stats;

  public LinkController(
      AccountRepository accounts,
      LinkRepository repository,
      LinkService links,
      AppProperties p,
      dev.linktracker.clicks.ClickCollector clicks,
      StatsService stats) {
    this.accounts = accounts;
    this.repository = repository;
    this.links = links;
    this.clicks = clicks;
    this.stats = stats;
    this.origin = p.publicUrl().toString().replaceAll("/$", "");
  }

  public record CreateRequest(
      @NotBlank @Size(max = 120) String name,
      @NotBlank @Size(max = 4096) String destinationUrl,
      @NotBlank @Size(max = 100) String utmSource,
      @NotBlank @Size(max = 100) String utmMedium,
      @NotBlank @Size(max = 100) String utmCampaign,
      Instant expiresAt) {}

  public record UpdateRequest(@NotNull @AssertFalse Boolean active) {}

  public record LinkView(
      UUID id,
      String code,
      String shortUrl,
      String name,
      String destinationUrl,
      String utmSource,
      String utmMedium,
      String utmCampaign,
      boolean active,
      Instant expiresAt,
      Instant createdAt,
      long clicks) {}

  public record Page(int page, int size, long total, List<LinkView> items) {}

  private LinkView view(LinkRecord l, long clicks) {
    return new LinkView(
        l.id(),
        l.code(),
        origin + "/" + l.code(),
        l.name(),
        l.destinationUrl(),
        l.utmSource(),
        l.utmMedium(),
        l.utmCampaign(),
        l.active(),
        l.expiresAt(),
        l.createdAt(),
        clicks);
  }

  @PostMapping("/api/links")
  ResponseEntity<LinkView> create(
      @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateRequest request) {
    var link = links.create(accounts.require(jwt.getSubject()), request);
    return ResponseEntity.status(201).body(view(link, 0));
  }

  @GetMapping("/api/links")
  Page list(
      @AuthenticationPrincipal Jwt jwt,
      @RequestParam(defaultValue = "0") @Min(0) @Max(100000) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    var account = accounts.require(jwt.getSubject());
    return new Page(
        page,
        size,
        repository.count(account.workspaceId()),
        repository.list(account.workspaceId(), page, size).stream()
            .map(v -> view(v.link(), v.clicks()))
            .toList());
  }

  @PatchMapping("/api/links/{id}")
  LinkView deactivate(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable UUID id,
      @Valid @RequestBody UpdateRequest request) {
    var link = links.deactivate(accounts.require(jwt.getSubject()), id);
    return view(link, repository.countClicks(link.id()));
  }

  @GetMapping("/{code:[A-Za-z0-9]{8}}")
  ResponseEntity<Void> redirect(@PathVariable String code, HttpServletRequest request) {
    var link = links.resolve(code);
    String target = links.destination(link);
    if (request.getMethod().equals("GET")) clicks.record(link.id());
    return ResponseEntity.status(302)
        .header(HttpHeaders.LOCATION, target)
        .header(HttpHeaders.CACHE_CONTROL, "no-store")
        .build();
  }

  @GetMapping("/api/links/{id}/stats")
  StatsService.Stats stats(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable UUID id,
      @RequestParam java.time.LocalDate from,
      @RequestParam java.time.LocalDate to) {
    return stats.forLink(id, accounts.require(jwt.getSubject()).workspaceId(), from, to);
  }
}
