package vn.iotstar.models;

public record LoginResponse(
    String token,
    String refreshToken,
    String tokenType,
    long expiresIn,
    long refreshExpiresIn
) {}
