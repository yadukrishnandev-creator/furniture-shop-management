package com.furnitureshop.user;

public record AuthUserResponse(
        Long id,
        String username,
        String fullName,
        String email,
        Role role,
        Long branchId,
        String branchName,
        boolean active
) {
}