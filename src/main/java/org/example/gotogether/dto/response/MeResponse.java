package org.example.gotogether.dto.response;

import org.example.gotogether.entity.User;
import org.example.gotogether.enums.UserRole;

public record MeResponse(
        Long id,
        String name,
        String email,
        String phone,
        UserRole role,
        boolean active
) {
    public static MeResponse from(User user) {
        return new MeResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.isActive()
        );
    }
}
