package dao;

import config.DatabaseConfig;
import model.BookCatalogEntry;
import model.BookReport;
import model.Loan;
import model.OverdueUserReport;
import model.ProcedureResult;
import model.UserDirectoryEntry;
import model.UserSummary;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class LibraryRepository {
    private static final String OPEN_LOANS_SQL = """
            SELECT p.id_prestamo, e.codigo_barras, l.titulo, u.nombre_usuario,
                   p.fecha_prestamo, p.fecha_vencimiento,
                   CASE WHEN p.fecha_vencimiento < CURRENT_TIMESTAMP THEN 'vencido' ELSE 'activo' END AS estado_actual,
                   fn_dias_retraso(p.id_prestamo) AS dias_retraso
            FROM prestamos p
            JOIN ejemplares e ON e.id_ejemplar = p.id_ejemplar
            JOIN libros l ON l.id_libro = e.id_libro
            JOIN usuarios u ON u.id_usuario = p.id_usuario
            WHERE p.fecha_devolucion IS NULL
              AND (? IS NULL OR u.nombre_usuario = ?)
            ORDER BY p.fecha_vencimiento, p.id_prestamo
            """;

    private static final String MOST_REQUESTED_BOOKS_SQL = """
            SELECT l.titulo, l.autor, COUNT(p.id_prestamo) AS total_prestamos
            FROM prestamos p
            JOIN ejemplares e ON e.id_ejemplar = p.id_ejemplar
            JOIN libros l ON l.id_libro = e.id_libro
            GROUP BY l.id_libro, l.titulo, l.autor
            HAVING COUNT(p.id_prestamo) > 0
            ORDER BY total_prestamos DESC, l.titulo
            LIMIT 100
            """;

    private static final String OVERDUE_USERS_SQL = """
            SELECT u.nombre_usuario, u.nombre_completo,
                   COUNT(p.id_prestamo) AS prestamos_vencidos,
                   MAX(fn_dias_retraso(p.id_prestamo)) AS maximo_retraso
            FROM usuarios u
            JOIN prestamos p ON p.id_usuario = u.id_usuario
            JOIN ejemplares e ON e.id_ejemplar = p.id_ejemplar
            JOIN libros l ON l.id_libro = e.id_libro
            WHERE p.fecha_devolucion IS NULL
              AND p.fecha_vencimiento < CURRENT_TIMESTAMP
            GROUP BY u.id_usuario, u.nombre_usuario, u.nombre_completo
            HAVING COUNT(p.id_prestamo) > 0
            ORDER BY prestamos_vencidos DESC, maximo_retraso DESC
            LIMIT 100
            """;

    private static final String BOOK_CATALOG_SQL = """
            SELECT l.id_libro, l.isbn, l.titulo, l.autor, l.editorial, l.anio_publicacion, l.categoria,
                   COUNT(e.id_ejemplar) AS ejemplares_totales,
                   COALESCE(SUM(CASE WHEN e.estado = 'disponible' THEN 1 ELSE 0 END), 0) AS ejemplares_disponibles
            FROM libros l
            LEFT JOIN ejemplares e ON e.id_libro = l.id_libro
            GROUP BY l.id_libro, l.isbn, l.titulo, l.autor, l.editorial, l.anio_publicacion, l.categoria
            ORDER BY l.titulo
            """;

    private static final String USER_DIRECTORY_SQL = """
            SELECT id_usuario, nombre_usuario, nombre_completo, rol, estado, correo, telefono,
                   limite_prestamos, fecha_alta
            FROM usuarios
            ORDER BY nombre_completo, nombre_usuario
            """;

    public List<Loan> findOpenLoans(String username) throws SQLException {
        List<Loan> loans = new ArrayList<>();
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(OPEN_LOANS_SQL)) {
            statement.setString(1, username);
            statement.setString(2, username);
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    loans.add(new Loan(
                            results.getInt("id_prestamo"),
                            results.getString("codigo_barras"),
                            results.getString("titulo"),
                            results.getString("nombre_usuario"),
                            results.getTimestamp("fecha_prestamo").toLocalDateTime(),
                            results.getTimestamp("fecha_vencimiento").toLocalDateTime(),
                            results.getString("estado_actual"),
                            results.getInt("dias_retraso")
                    ));
                }
            }
        }
        return loans;
    }

    public List<BookReport> findMostRequestedBooks() throws SQLException {
        List<BookReport> report = new ArrayList<>();
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(MOST_REQUESTED_BOOKS_SQL);
             ResultSet results = statement.executeQuery()) {
            while (results.next()) {
                report.add(new BookReport(
                        results.getString("titulo"),
                        results.getString("autor"),
                        results.getLong("total_prestamos")
                ));
            }
        }
        return report;
    }

    public List<OverdueUserReport> findOverdueUsers() throws SQLException {
        List<OverdueUserReport> report = new ArrayList<>();
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(OVERDUE_USERS_SQL);
             ResultSet results = statement.executeQuery()) {
            while (results.next()) {
                report.add(new OverdueUserReport(
                        results.getString("nombre_usuario"),
                        results.getString("nombre_completo"),
                        results.getLong("prestamos_vencidos"),
                        results.getInt("maximo_retraso")
                ));
            }
        }
        return report;
    }

    public List<BookCatalogEntry> findBookCatalog() throws SQLException {
        List<BookCatalogEntry> books = new ArrayList<>();
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(BOOK_CATALOG_SQL);
             ResultSet results = statement.executeQuery()) {
            while (results.next()) {
                int year = results.getInt("anio_publicacion");
                Integer publicationYear = results.wasNull() ? null : year;
                books.add(new BookCatalogEntry(
                        results.getInt("id_libro"),
                        results.getString("isbn"),
                        results.getString("titulo"),
                        results.getString("autor"),
                        results.getString("editorial"),
                        publicationYear,
                        results.getString("categoria"),
                        results.getLong("ejemplares_totales"),
                        results.getLong("ejemplares_disponibles")
                ));
            }
        }
        return books;
    }

    public List<UserDirectoryEntry> findUserDirectory() throws SQLException {
        List<UserDirectoryEntry> users = new ArrayList<>();
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(USER_DIRECTORY_SQL);
             ResultSet results = statement.executeQuery()) {
            while (results.next()) {
                users.add(new UserDirectoryEntry(
                        results.getInt("id_usuario"),
                        results.getString("nombre_usuario"),
                        results.getString("nombre_completo"),
                        results.getString("rol"),
                        results.getString("estado"),
                        results.getString("correo"),
                        results.getString("telefono"),
                        results.getInt("limite_prestamos"),
                        results.getTimestamp("fecha_alta").toLocalDateTime()
                ));
            }
        }
        return users;
    }

    public ProcedureResult registerReturn(String barcode) throws SQLException {
        try (Connection connection = DatabaseConfig.getConnection()) {
            setAuditUser(connection);
            try (CallableStatement statement = connection.prepareCall("{call sp_registrar_devolucion(?, ?, ?)}")) {
                statement.setString(1, barcode);
                statement.registerOutParameter(2, Types.INTEGER);
                statement.registerOutParameter(3, Types.VARCHAR);
                statement.execute();
                return new ProcedureResult(statement.getString(3), statement.getInt(2), null, null);
            }
        }
    }

    public ProcedureResult registerLoan(String barcode, String username, int loanDays) throws SQLException {
        try (Connection connection = DatabaseConfig.getConnection()) {
            setAuditUser(connection);
            try (CallableStatement statement = connection.prepareCall("{call sp_registrar_prestamo(?, ?, ?, ?, ?, ?)}")) {
                statement.setString(1, barcode);
                statement.setString(2, username);
                statement.setInt(3, loanDays);
                statement.registerOutParameter(4, Types.INTEGER);
                statement.registerOutParameter(5, Types.TIMESTAMP);
                statement.registerOutParameter(6, Types.VARCHAR);
                statement.execute();
                Timestamp dueAt = statement.getTimestamp(5);
                int loanId = statement.getInt(4);
                Integer returnedLoanId = statement.wasNull() ? null : loanId;
                return new ProcedureResult(
                        statement.getString(6),
                        null,
                        returnedLoanId,
                        dueAt == null ? null : dueAt.toLocalDateTime()
                );
            }
        }
    }

    public UserSummary getUserSummary(String username) throws SQLException {
        try (Connection connection = DatabaseConfig.getConnection();
             CallableStatement statement = connection.prepareCall("{call sp_resumen_usuario(?, ?, ?, ?)}")) {
            statement.setString(1, username);
            statement.registerOutParameter(2, Types.INTEGER);
            statement.registerOutParameter(3, Types.INTEGER);
            statement.registerOutParameter(4, Types.INTEGER);
            statement.execute();
            return new UserSummary(statement.getInt(2), statement.getInt(3), statement.getInt(4));
        }
    }

    private void setAuditUser(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SET @app_usuario = ?")) {
            statement.setString(1, DatabaseConfig.getApplicationUser());
            statement.execute();
        }
    }
}