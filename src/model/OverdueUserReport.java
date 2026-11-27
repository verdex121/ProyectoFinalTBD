package model;

public record OverdueUserReport(String username, String fullName, long overdueLoans, int maximumOverdueDays) {
}