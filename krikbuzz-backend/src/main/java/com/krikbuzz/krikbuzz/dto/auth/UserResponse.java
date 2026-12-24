package com.krikbuzz.krikbuzz.dto.auth;

import com.krikbuzz.krikbuzz.entity.User;
import com.krikbuzz.krikbuzz.enums.Role;

public record UserResponse(Long id, String displayName, String email, Role role) {
    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getDisplayName(), user.getEmail(), user.getRole());
    }
}
