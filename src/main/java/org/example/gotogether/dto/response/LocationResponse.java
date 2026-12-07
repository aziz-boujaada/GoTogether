package org.example.gotogether.dto.response;

public record LocationResponse(
        String name,
        String region,
        double latitude,
        double longitude,
        String sourceId
) {
}
