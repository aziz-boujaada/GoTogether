package org.example.gotogether.dto.response;

public record LoginResponse(String accessToken, String tokenType, AuthenticatedUserResponse user) {
}
