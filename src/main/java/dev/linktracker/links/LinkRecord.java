package dev.linktracker.links;

import java.time.Instant;
import java.util.UUID;

public record LinkRecord(
    UUID id,
    UUID workspaceId,
    String code,
    String name,
    String destinationUrl,
    String utmSource,
    String utmMedium,
    String utmCampaign,
    boolean active,
    Instant expiresAt,
    Instant createdAt) {}
