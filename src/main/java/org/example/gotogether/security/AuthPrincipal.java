package org.example.gotogether.security;

import org.example.gotogether.enums.UserRole;

public record AuthPrincipal(Long userId, UserRole role) {
}
