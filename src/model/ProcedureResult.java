package model;

import java.time.LocalDateTime;

public record ProcedureResult(String message, Integer overdueDays, Integer loanId, LocalDateTime dueAt) {
}