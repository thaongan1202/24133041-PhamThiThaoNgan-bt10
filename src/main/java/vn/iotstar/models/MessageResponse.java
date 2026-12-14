package vn.iotstar.models;

public record MessageResponse(
    String message,
    int affectedCount
) {}
