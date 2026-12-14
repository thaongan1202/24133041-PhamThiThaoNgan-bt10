package vn.iotstar.models;

import java.time.Instant;
import vn.iotstar.entity.Token;
import vn.iotstar.entity.TokenType;

public record TokenInfoResponse(
    Long id,
    String jti,
    TokenType tokenType,
    String tokenPreview,
    boolean revoked,
    boolean expired,
    boolean active,
    Instant expiresAt,
    Instant revokedAt,
    Instant createdAt
) {
    public static TokenInfoResponse from(Token entity) {
        String raw = entity.getToken();
        String preview = raw.length() > 36
            ? raw.substring(0, 20) + "..." + raw.substring(raw.length() - 12)
            : raw;
        return new TokenInfoResponse(
            entity.getId(),
            entity.getJti(),
            entity.getTokenType(),
            preview,
            entity.isRevoked(),
            entity.isExpired(),
            entity.isActive(),
            entity.getExpiresAt(),
            entity.getRevokedAt(),
            entity.getCreatedAt()
        );
    }
}
