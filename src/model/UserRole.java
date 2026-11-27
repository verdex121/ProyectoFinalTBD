package model;

import java.util.Locale;

public enum UserRole {
    LECTOR,
    BIBLIOTECARIO,
    ADMINISTRADOR;

    public static UserRole fromDatabase(String role) {
        return UserRole.valueOf(role.toUpperCase(Locale.ROOT));
    }

    public boolean canManageLoans() {
        return this == BIBLIOTECARIO || this == ADMINISTRADOR;
    }
}