package ui;

import javax.swing.SwingUtilities;

public final class LibraryApplication {
    private LibraryApplication() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}