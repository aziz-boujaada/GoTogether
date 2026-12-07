package org.example.gotogether.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.example.gotogether.entity.Driver;
import org.example.gotogether.entity.User;
import org.example.gotogether.enums.UserRole;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RegisteredUserResponse(
        Long id,
        String name,
        String email,
        String phone,
        UserRole role,
        boolean active,
        String permisNumber
) {
    public static RegisteredUserResponse from(User user) {
        String permisNumber = user instanceof Driver driver
                ? driver.getPermisNumber()
                : null;
        return new RegisteredUserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.isActive(),
                permisNumber
        );
    }
}
