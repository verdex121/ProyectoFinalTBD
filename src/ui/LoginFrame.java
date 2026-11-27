package ui;

import model.LibraryUser;
import service.AuthenticationService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Optional;

public class LoginFrame extends JFrame {
    private final AuthenticationService authenticationService = new AuthenticationService();
    private final JTextField usernameField = new JTextField(28);
    private final JPasswordField passwordField = new JPasswordField(28);
    private final JButton loginButton = new JButton("Iniciar sesión");

    public LoginFrame() {
        super("Acceso - Sistema de biblioteca");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(620, 280);
        setResizable(false);
        setLocationRelativeTo(null);
        usernameField.setFont(usernameField.getFont().deriveFont(Font.PLAIN, 16f));
        passwordField.setFont(passwordField.getFont().deriveFont(Font.PLAIN, 16f));
        usernameField.setPreferredSize(new Dimension(340, 38));
        passwordField.setPreferredSize(new Dimension(340, 38));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.insets = new Insets(6, 6, 6, 6);
        constraints.anchor = GridBagConstraints.WEST;

        constraints.gridx = 0;
        constraints.gridy = 0;
        form.add(new JLabel("Nombre de usuario:"), constraints);
        constraints.gridx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.weightx = 1;
        form.add(usernameField, constraints);

        constraints.gridx = 0;
        constraints.gridy = 1;
        form.add(new JLabel("Contraseña:"), constraints);
        constraints.gridx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        form.add(passwordField, constraints);

        constraints.gridx = 1;
        constraints.gridy = 2;
        constraints.fill = GridBagConstraints.NONE;
        constraints.weightx = 0;
        constraints.anchor = GridBagConstraints.EAST;
        form.add(loginButton, constraints);
        loginButton.addActionListener(event -> login());
        getRootPane().setDefaultButton(loginButton);
        add(form);
    }

    private void login() {
        char[] password = passwordField.getPassword();
        loginButton.setEnabled(false);
        try {
            Optional<LibraryUser> user = authenticationService.authenticate(usernameField.getText(), password);
            if (user.isEmpty()) {
                JOptionPane.showMessageDialog(this,
                        "Usuario o contraseña incorrectos, o la cuenta no está activa.",
                        "No se pudo iniciar sesión", JOptionPane.WARNING_MESSAGE);
                passwordField.setText("");
                return;
            }
            dispose();
            new LibraryFrame(user.get()).setVisible(true);
        } catch (IllegalArgumentException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Datos requeridos", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException exception) {
            String state = exception.getSQLState();
            String message = "No se pudo validar el acceso en MySQL"
                    + (state == null ? "" : " (" + state + ")") + ": " + exception.getMessage();
            JOptionPane.showMessageDialog(this, message, "Error de base de datos", JOptionPane.ERROR_MESSAGE);
        } finally {
            Arrays.fill(password, '\0');
            loginButton.setEnabled(true);
        }
    }
}