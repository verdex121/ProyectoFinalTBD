package dao;

import config.DatabaseConfig;
import model.LibraryUser;
import model.UserRole;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

public class UserRepository {
    private static final String FIND_ACTIVE_USER_SQL = """
            SELECT id_usuario, nombre_usuario, nombre_completo, rol, contrasena_hash
            FROM usuarios
            WHERE nombre_usuario = ? AND estado = 'activo'
            """;

    public Optional<LibraryUser> authenticate(String username, char[] password) throws SQLException {
        String passwordHash = hashPassword(password);
        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_ACTIVE_USER_SQL)) {
            statement.setString(1, username);
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    return Optional.empty();
                }

                String storedHash = results.getString("contrasena_hash");
                if (!matchesHash(storedHash, passwordHash)) {
                    return Optional.empty();
                }

                UserRole role;
                try {
                    role = UserRole.fromDatabase(results.getString("rol"));
                } catch (IllegalArgumentException exception) {
                    return Optional.empty();
                }
                return Optional.of(new LibraryUser(
                        results.getInt("id_usuario"),
                        results.getString("nombre_usuario"),
                        results.getString("nombre_completo"),
                        role
                ));
            }
        }
    }

    private String hashPassword(char[] password) throws SQLException {
        try {
            ByteBuffer encoded = StandardCharsets.UTF_8.encode(CharBuffer.wrap(password));
            byte[] passwordBytes = new byte[encoded.remaining()];
            encoded.get(passwordBytes);
            try {
                byte[] hash = MessageDigest.getInstance("SHA-256").digest(passwordBytes);
                return HexFormat.of().formatHex(hash);
            } finally {
                Arrays.fill(passwordBytes, (byte) 0);
            }
        } catch (NoSuchAlgorithmException exception) {
            throw new SQLException("No está disponible SHA-256 para validar el acceso.", exception);
        }
    }

    private boolean matchesHash(String storedHash, String passwordHash) {
        if (storedHash == null) {
            return false;
        }
        byte[] storedBytes = storedHash.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII);
        byte[] suppliedBytes = passwordHash.getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(storedBytes, suppliedBytes);
    }
}