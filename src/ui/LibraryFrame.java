package ui;

import model.BookReport;
import model.BookCatalogEntry;
import model.LibraryUser;
import model.Loan;
import model.OverdueUserReport;
import model.ProcedureResult;
import model.UserDirectoryEntry;
import model.UserSummary;
import service.LibraryService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;

public class LibraryFrame extends JFrame {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final LibraryService service = new LibraryService();
    private final LibraryUser user;
    private final JTextField barcodeField = new JTextField(14);
    private final JTextField usernameField = new JTextField(14);
    private final JTextField loanDaysField = new JTextField("14", 4);
    private final JLabel summaryLabel = new JLabel("Resumen de usuario: ingresa un usuario y presiona Consultar.");
    private final JLabel statusLabel = new JLabel("Listo.");
    private final DefaultTableModel loansModel = createModel(
            "ID", "Código de barras", "Libro", "Usuario", "Fecha de préstamo", "Vencimiento", "Estado", "Días de retraso");
    private final DefaultTableModel booksModel = createModel("Libro", "Autor", "Préstamos");
    private final DefaultTableModel overdueUsersModel = createModel(
            "Usuario", "Nombre", "Préstamos vencidos", "Máximo de días de retraso");
    private final DefaultTableModel bookCatalogModel = createModel(
            "ID", "ISBN", "Título", "Autor", "Editorial", "Año", "Categoría", "Ejemplares", "Disponibles");
    private final DefaultTableModel userDirectoryModel = createModel(
            "ID", "Usuario", "Nombre completo", "Rol", "Estado", "Correo", "Teléfono", "Límite", "Fecha de alta");

    public LibraryFrame(LibraryUser user) {
        super("Sistema de biblioteca - MySQL");
        this.user = user;
        usernameField.setText(user.username());
        if (!user.role().canManageLoans()) {
            usernameField.setEditable(false);
        }
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 680);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));

        JPanel userPanel = new JPanel(new BorderLayout());
        userPanel.setBorder(BorderFactory.createEmptyBorder(8, 10, 0, 10));
        userPanel.add(new JLabel("Sesión: " + user.fullName() + " (" + user.role().name().toLowerCase(java.util.Locale.ROOT) + ")"), BorderLayout.WEST);
        JButton logoutButton = new JButton("Cerrar sesión");
        logoutButton.addActionListener(event -> logout());
        userPanel.add(logoutButton, BorderLayout.EAST);
        add(userPanel, BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab(user.role().canManageLoans() ? "Préstamos" : "Mis préstamos", createLoansPanel());
        if (user.role().canManageLoans()) {
            tabs.addTab("Libros más solicitados", createReportPanel(
                    new JTable(booksModel), () -> runSafely(this::refreshBooks)));
            tabs.addTab("Usuarios con retrasos", createReportPanel(
                    new JTable(overdueUsersModel), () -> runSafely(this::refreshOverdueUsers)));
        }
        if (user.role() == model.UserRole.ADMINISTRADOR) {
            tabs.addTab("Catálogo completo", createReportPanel(
                    new JTable(bookCatalogModel), () -> runSafely(this::refreshBookCatalog)));
            tabs.addTab("Usuarios", createReportPanel(
                    new JTable(userDirectoryModel), () -> runSafely(this::refreshUserDirectory)));
        }
        add(tabs, BorderLayout.CENTER);

        statusLabel.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));
        add(statusLabel, BorderLayout.SOUTH);
        refreshOnStartup();
    }

    private JPanel createLoansPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel actions = new JPanel(new GridBagLayout());
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.insets = new Insets(4, 5, 4, 5);
        constraints.anchor = GridBagConstraints.WEST;

        if (user.role().canManageLoans()) {
            addField(actions, constraints, 0, "Código de barras", barcodeField);
            addField(actions, constraints, 2, "Nombre de usuario", usernameField);
            addField(actions, constraints, 4, "Días", loanDaysField);

            JButton loanButton = new JButton("Registrar préstamo");
            loanButton.addActionListener(event -> runSafely(this::registerLoan));
            constraints.gridx = 6;
            constraints.gridy = 0;
            constraints.gridwidth = 2;
            actions.add(loanButton, constraints);

            JButton returnButton = new JButton("Registrar devolución");
            returnButton.addActionListener(event -> runSafely(this::registerReturn));
            constraints.gridx = 8;
            actions.add(returnButton, constraints);
        } else {
            addField(actions, constraints, 0, "Mi usuario", usernameField);
        }

        JButton summaryButton = new JButton("Consultar resumen");
        summaryButton.addActionListener(event -> runSafely(this::showUserSummary));
        constraints.gridx = user.role().canManageLoans() ? 0 : 2;
        constraints.gridy = user.role().canManageLoans() ? 1 : 0;
        constraints.gridwidth = 2;
        actions.add(summaryButton, constraints);

        summaryLabel.setHorizontalAlignment(SwingConstants.LEFT);
        constraints.gridx = user.role().canManageLoans() ? 2 : 0;
        constraints.gridy = 1;
        constraints.gridwidth = user.role().canManageLoans() ? 7 : 9;
        constraints.weightx = 1;
        actions.add(summaryLabel, constraints);

        JPanel tablePanel = new JPanel(new BorderLayout(6, 6));
        JButton refreshButton = new JButton("Actualizar préstamos");
        refreshButton.addActionListener(event -> runSafely(this::refreshLoans));
        JPanel refreshPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        refreshPanel.add(refreshButton);
        tablePanel.add(refreshPanel, BorderLayout.NORTH);
        tablePanel.add(new JScrollPane(new JTable(loansModel)), BorderLayout.CENTER);

        panel.add(actions, BorderLayout.NORTH);
        panel.add(tablePanel, BorderLayout.CENTER);
        return panel;
    }

    private JPanel createReportPanel(JTable table, Runnable refreshAction) {
        JPanel panel = new JPanel(new BorderLayout(6, 6));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JButton refreshButton = new JButton("Actualizar reporte");
        refreshButton.addActionListener(event -> refreshAction.run());
        JPanel refreshPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        refreshPanel.add(refreshButton);
        panel.add(refreshPanel, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    private void addField(JPanel panel, GridBagConstraints constraints, int x, String label, JTextField field) {
        constraints.gridy = 0;
        constraints.gridx = x;
        constraints.gridwidth = 1;
        constraints.weightx = 0;
        panel.add(new JLabel(label + ":"), constraints);
        constraints.gridx = x + 1;
        panel.add(field, constraints);
    }

    private void refreshOnStartup() {
        try {
            refreshLoans();
            if (user.role().canManageLoans()) {
                refreshBooks();
                refreshOverdueUsers();
            }
            if (user.role() == model.UserRole.ADMINISTRADOR) {
                refreshBookCatalog();
                refreshUserDirectory();
            }
            statusLabel.setText("Conectado a la base de datos biblioteca.");
        } catch (SQLException exception) {
            statusLabel.setText(formatSqlError(exception));
        }
    }

    private void refreshAll() throws SQLException {
        refreshLoans();
        refreshBooks();
        refreshOverdueUsers();
    }

    private void refreshLoans() throws SQLException {
        loansModel.setRowCount(0);
        for (Loan loan : service.getOpenLoans(user)) {
            loansModel.addRow(new Object[]{
                    loan.id(), loan.barcode(), loan.title(), loan.username(),
                    DATE_FORMAT.format(loan.borrowedAt()), DATE_FORMAT.format(loan.dueAt()),
                    loan.status(), loan.overdueDays()
            });
        }
        statusLabel.setText("Préstamos abiertos cargados: " + loansModel.getRowCount());
    }

    private void refreshBooks() throws SQLException {
        booksModel.setRowCount(0);
        for (BookReport report : service.getMostRequestedBooks(user)) {
            booksModel.addRow(new Object[]{report.title(), report.author(), report.loanCount()});
        }
        statusLabel.setText("Reporte de libros actualizado: " + booksModel.getRowCount() + " resultados.");
    }

    private void refreshOverdueUsers() throws SQLException {
        overdueUsersModel.setRowCount(0);
        for (OverdueUserReport report : service.getOverdueUsers(user)) {
            overdueUsersModel.addRow(new Object[]{
                    report.username(), report.fullName(), report.overdueLoans(), report.maximumOverdueDays()
            });
        }
        statusLabel.setText("Reporte de usuarios vencidos actualizado: " + overdueUsersModel.getRowCount() + " resultados.");
    }

    private void refreshBookCatalog() throws SQLException {
        bookCatalogModel.setRowCount(0);
        for (BookCatalogEntry book : service.getBookCatalog(user)) {
            bookCatalogModel.addRow(new Object[]{
                    book.id(), book.isbn(), book.title(), book.author(), book.publisher(),
                    book.publicationYear(), book.category(), book.totalCopies(), book.availableCopies()
            });
        }
        statusLabel.setText("Catálogo cargado: " + bookCatalogModel.getRowCount() + " libros.");
    }

    private void refreshUserDirectory() throws SQLException {
        userDirectoryModel.setRowCount(0);
        for (UserDirectoryEntry entry : service.getUserDirectory(user)) {
            userDirectoryModel.addRow(new Object[]{
                    entry.id(), entry.username(), entry.fullName(), entry.role(), entry.status(),
                    entry.email(), entry.phone(), entry.loanLimit(), DATE_FORMAT.format(entry.registeredAt())
            });
        }
        statusLabel.setText("Usuarios cargados: " + userDirectoryModel.getRowCount() + " resultados.");
    }

    private void registerLoan() throws SQLException {
        int loanDays;
        try {
            loanDays = Integer.parseInt(loanDaysField.getText().trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Escribe un número válido de días de préstamo.");
        }

        ProcedureResult result = service.registerLoan(user,
                barcodeField.getText(), usernameField.getText(), loanDays);
        String message = result.message() == null ? "El procedimiento no devolvió un mensaje." : result.message();
        if (result.dueAt() != null) {
            message += "\nFecha de vencimiento: " + DATE_FORMAT.format(result.dueAt());
        }
        boolean success = result.message() != null && result.message().toLowerCase().contains("correctamente");
        showProcedureMessage(message, success);
        if (success) {
            refreshAll();
        }
    }

    private void registerReturn() throws SQLException {
        ProcedureResult result = service.registerReturn(user, barcodeField.getText());
        String message = result.message() == null ? "Sin mensaje del procedimiento." : result.message();
        if (result.overdueDays() != null) {
            message += "\nDías de retraso: " + result.overdueDays();
        }
        boolean success = result.message() != null && result.message().toLowerCase().contains("correctamente");
        showProcedureMessage(message, success);
        if (success) {
            refreshAll();
        }
    }

    private void showUserSummary() throws SQLException {
        UserSummary summary = service.getUserSummary(user, usernameField.getText());
        summaryLabel.setText("Activos: " + summary.activeLoans()
                + " | Vencidos: " + summary.overdueLoans()
                + " | Límite: " + summary.loanLimit());
        statusLabel.setText("Resumen consultado para " + user.username() + ".");
    }

    private void logout() {
        dispose();
        new LoginFrame().setVisible(true);
    }

    private void showProcedureMessage(String message, boolean success) {
        int messageType = success ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE;
        JOptionPane.showMessageDialog(this, message, success ? "Operación confirmada" : "Operación no completada", messageType);
        statusLabel.setText(message.replace('\n', ' '));
    }

    private void runSafely(SqlAction action) {
        try {
            action.run();
        } catch (SQLException exception) {
            String message = formatSqlError(exception);
            statusLabel.setText(message);
            JOptionPane.showMessageDialog(this, message, "Error de base de datos", JOptionPane.ERROR_MESSAGE);
        } catch (IllegalArgumentException exception) {
            statusLabel.setText(exception.getMessage());
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Datos no válidos", JOptionPane.WARNING_MESSAGE);
        } catch (SecurityException exception) {
            statusLabel.setText(exception.getMessage());
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Acceso denegado", JOptionPane.WARNING_MESSAGE);
        }
    }

    private String formatSqlError(SQLException exception) {
        String state = exception.getSQLState();
        String prefix = "Error de MySQL" + (state == null ? "" : " (" + state + ")") + ": ";
        return prefix + exception.getMessage();
    }

    private static DefaultTableModel createModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    @FunctionalInterface
    private interface SqlAction {
        void run() throws SQLException;
    }
}