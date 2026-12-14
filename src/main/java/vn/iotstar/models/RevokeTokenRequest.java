package vn.iotstar.models;

public record RevokeTokenRequest(
    String token,
    Long tokenId
) {}
