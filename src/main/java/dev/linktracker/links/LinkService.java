package dev.linktracker.links;

import dev.linktracker.auth.AccountRepository.Account;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LinkService {
  private final LinkRepository repository;
  private final DestinationPolicy destinations;
  private final CodeGenerator codes;
  private final LinkCache cache;

  public LinkService(
      LinkRepository repository,
      DestinationPolicy destinations,
      CodeGenerator codes,
      LinkCache cache) {
    this.repository = repository;
    this.destinations = destinations;
    this.codes = codes;
    this.cache = cache;
  }

  @Transactional
  public LinkRecord create(Account account, LinkController.CreateRequest request) {
    destinations.validate(request.destinationUrl());
    if (request.expiresAt() != null && !request.expiresAt().isAfter(Instant.now()))
      throw new IllegalArgumentException("Expiry must be in the future.");
    for (int attempt = 0; attempt < 5; attempt++) {
      var link =
          new LinkRecord(
              UUID.randomUUID(),
              account.workspaceId(),
              codes.next(),
              request.name().trim(),
              request.destinationUrl().trim(),
              request.utmSource().trim(),
              request.utmMedium().trim(),
              request.utmCampaign().trim(),
              true,
              request.expiresAt(),
              Instant.now());
      var inserted = repository.insert(link);
      if (inserted.isPresent()) {
        repository.audit(account.id(), link.id(), "link.created");
        return inserted.get();
      }
    }
    throw new ResponseStatusException(
        HttpStatus.SERVICE_UNAVAILABLE, "Unable to allocate a short code. Try again.");
  }

  public LinkRecord require(UUID id, UUID workspace) {
    return repository
        .byId(id, workspace)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Link not found."));
  }

  @Transactional
  public LinkRecord deactivate(Account account, UUID id) {
    var link = require(id, account.workspaceId());
    if (!link.active()) return link;
    var updated = repository.deactivate(id, account.workspaceId());
    repository.audit(account.id(), id, "link.deactivated");
    org.springframework.transaction.support.TransactionSynchronizationManager
        .registerSynchronization(
            new org.springframework.transaction.support.TransactionSynchronization() {
              @Override
              public void afterCommit() {
                cache.evict(link.code());
              }
            });
    return updated;
  }

  public LinkRecord resolve(String code) {
    var link =
        cache
            .get(code)
            .or(
                () ->
                    repository
                        .byCode(code)
                        .map(
                            found -> {
                              cache.put(found);
                              return found;
                            }))
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Link not found."));
    if (!link.active() || (link.expiresAt() != null && !link.expiresAt().isAfter(Instant.now())))
      throw new ResponseStatusException(HttpStatus.GONE, "This link is no longer available.");
    try {
      destinations.validate(link.destinationUrl());
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(
          HttpStatus.GONE, "This destination is no longer available.");
    }
    return link;
  }

  public String destination(LinkRecord link) {
    return destinations.build(
        link.destinationUrl(), link.utmSource(), link.utmMedium(), link.utmCampaign());
  }
}
