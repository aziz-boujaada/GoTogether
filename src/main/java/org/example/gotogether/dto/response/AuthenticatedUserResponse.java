package org.example.gotogether.dto.response;

import org.example.gotogether.entity.User;
import org.example.gotogether.enums.UserRole;

public record AuthenticatedUserResponse(Long id, String name, UserRole role) {
    public static AuthenticatedUserResponse from(User user) {
        return new AuthenticatedUserResponse(user.getId(), user.getName(), user.getRole());
    }
}
