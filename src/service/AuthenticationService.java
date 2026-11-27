package service;

import dao.UserRepository;
import model.LibraryUser;

import java.sql.SQLException;
import java.util.Optional;

public class AuthenticationService {
    private final UserRepository userRepository;

    public AuthenticationService() {
        this(new UserRepository());
    }

    public AuthenticationService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Optional<LibraryUser> authenticate(String username, char[] password) throws SQLException {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("El nombre de usuario es obligatorio.");
        }
        if (password == null || password.length == 0) {
            throw new IllegalArgumentException("La contraseña es obligatoria.");
        }
        return userRepository.authenticate(username.trim(), password);
    }
}