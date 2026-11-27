package model;

import java.time.LocalDateTime;

public record UserDirectoryEntry(
        int id,
        String username,
        String fullName,
        String role,
        String status,
        String email,
        String phone,
        int loanLimit,
        LocalDateTime registeredAt
) {
}