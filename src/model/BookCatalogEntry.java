package model;

public record BookCatalogEntry(
        int id,
        String isbn,
        String title,
        String author,
        String publisher,
        Integer publicationYear,
        String category,
        long totalCopies,
        long availableCopies
) {
}