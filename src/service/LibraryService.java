package service;

import dao.LibraryRepository;
import model.BookCatalogEntry;
import model.BookReport;
import model.LibraryUser;
import model.Loan;
import model.OverdueUserReport;
import model.ProcedureResult;
import model.UserDirectoryEntry;
import model.UserSummary;

import java.sql.SQLException;
import java.util.List;

public class LibraryService {
    private final LibraryRepository repository;

    public LibraryService() {
        this(new LibraryRepository());
    }

    public LibraryService(LibraryRepository repository) {
        this.repository = repository;
    }

    public List<Loan> getOpenLoans(LibraryUser user) throws SQLException {
        requireSignedIn(user);
        return repository.findOpenLoans(user.role().canManageLoans() ? null : user.username());
    }

    public List<BookReport> getMostRequestedBooks(LibraryUser user) throws SQLException {
        requireStaff(user);
        return repository.findMostRequestedBooks();
    }

    public List<OverdueUserReport> getOverdueUsers(LibraryUser user) throws SQLException {
        requireStaff(user);
        return repository.findOverdueUsers();
    }

    public List<BookCatalogEntry> getBookCatalog(LibraryUser user) throws SQLException {
        requireAdministrator(user);
        return repository.findBookCatalog();
    }

    public List<UserDirectoryEntry> getUserDirectory(LibraryUser user) throws SQLException {
        requireAdministrator(user);
        return repository.findUserDirectory();
    }

    public ProcedureResult registerReturn(LibraryUser user, String barcode) throws SQLException {
        requireStaff(user);
        requireText(barcode, "El código de barras");
        return repository.registerReturn(barcode.trim());
    }

    public ProcedureResult registerLoan(LibraryUser user, String barcode, String username, int loanDays) throws SQLException {
        requireStaff(user);
        requireText(barcode, "El código de barras");
        requireText(username, "El nombre de usuario");
        if (loanDays < 1 || loanDays > 365) {
            throw new IllegalArgumentException("Los días de préstamo deben estar entre 1 y 365.");
        }
        return repository.registerLoan(barcode.trim(), username.trim(), loanDays);
    }

    public UserSummary getUserSummary(LibraryUser user, String username) throws SQLException {
        requireSignedIn(user);
        requireText(username, "El nombre de usuario");
        if (!user.role().canManageLoans() && !user.username().equalsIgnoreCase(username.trim())) {
            throw new SecurityException("Solo puedes consultar tu propio resumen de préstamos.");
        }
        return repository.getUserSummary(username.trim());
    }

    private void requireStaff(LibraryUser user) {
        requireSignedIn(user);
        if (!user.role().canManageLoans()) {
            throw new SecurityException("Esta función está disponible solo para bibliotecarios y administradores.");
        }
    }

    private void requireAdministrator(LibraryUser user) {
        requireSignedIn(user);
        if (user.role() != model.UserRole.ADMINISTRADOR) {
            throw new SecurityException("Esta función está disponible solo para administradores.");
        }
    }

    private void requireSignedIn(LibraryUser user) {
        if (user == null || user.role() == null) {
            throw new SecurityException("Debes iniciar sesión para acceder a esta función.");
        }
    }

    private void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " es obligatorio.");
        }
    }
}