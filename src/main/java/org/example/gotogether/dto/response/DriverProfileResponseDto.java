package org.example.gotogether.dto.response;

public record DriverProfileResponseDto(
        Long id,
        String name,
        String email,
        String phone
) {
}
