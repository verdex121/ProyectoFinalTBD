package model;

import java.time.LocalDateTime;

public record Loan(
        int id,
        String barcode,
        String title,
        String username,
        LocalDateTime borrowedAt,
        LocalDateTime dueAt,
        String status,
        int overdueDays
) {
}