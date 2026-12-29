package com.mvishnu777.sms;

import org.mindrot.jbcrypt.BCrypt;

import java.io.Console;
import java.sql.*;
import java.util.Scanner;

public final class StudentManagementApp {
    private static final Scanner INPUT = new Scanner(System.in);
    private static final String URL = env("DB_URL", "jdbc:mysql://localhost:3306/student_management?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
    private static final String DB_USER = env("DB_USER", "root");
    private static final String DB_PASSWORD = env("DB_PASSWORD", "");
    private static Connection connection;
    private static String signedInAs;

    private StudentManagementApp() {}

    public static void main(String[] args) {
        try {
            connection = DriverManager.getConnection(URL, DB_USER, DB_PASSWORD);
            ensureSchema();
            if (countUsers() == 0) createFirstAdmin();
            if (!login()) return;
            menu();
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
            System.err.println("Check MySQL is running and DB_URL, DB_USER, and DB_PASSWORD are set.");
        } finally {
            if (connection != null) try { connection.close(); } catch (SQLException ignored) {}
        }
    }

    private static String env(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }

    private static void ensureSchema() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS users (id BIGINT PRIMARY KEY AUTO_INCREMENT, username VARCHAR(80) NOT NULL UNIQUE, password_hash VARCHAR(100) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS students (id BIGINT PRIMARY KEY AUTO_INCREMENT, full_name VARCHAR(120) NOT NULL, email VARCHAR(254) NOT NULL UNIQUE, course VARCHAR(120) NOT NULL, year_level INT NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)");
        }
    }

    private static long countUsers() throws SQLException {
        try (Statement s = connection.createStatement(); ResultSet r = s.executeQuery("SELECT COUNT(*) FROM users")) { r.next(); return r.getLong(1); }
    }

    private static String readPassword(String prompt) {
        Console console = System.console();
        if (console != null) return new String(console.readPassword("%s", prompt));
        System.out.print(prompt + " (input will be visible): ");
        return INPUT.nextLine();
    }

    private static void createFirstAdmin() throws SQLException {
        System.out.println("No administrator exists yet. Create the first account.");
        String username = readNonEmpty("Admin username: ");
        String password;
        while (true) {
            password = readPassword("Choose a password (at least 10 characters): ");
            String confirmation = readPassword("Confirm password: ");
            if (password.length() >= 10 && password.equals(confirmation)) break;
            System.out.println("Passwords must match and contain at least 10 characters.");
        }
        try (PreparedStatement ps = connection.prepareStatement("INSERT INTO users(username, password_hash) VALUES (?, ?)")) {
            ps.setString(1, username);
            ps.setString(2, BCrypt.hashpw(password, BCrypt.gensalt(12)));
            ps.executeUpdate();
        }
        System.out.println("Administrator created. Sign in to continue.\n");
    }

    private static boolean login() throws SQLException {
        System.out.println("\n=== Student Management System ===");
        for (int attempt = 1; attempt <= 3; attempt++) {
            String username = readNonEmpty("Username: ");
            String password = readPassword("Password: ");
            try (PreparedStatement ps = connection.prepareStatement("SELECT password_hash FROM users WHERE username = ?")) {
                ps.setString(1, username);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && BCrypt.checkpw(password, rs.getString("password_hash"))) {
                        signedInAs = username;
                        System.out.println("\nSigned in as " + signedInAs + ".");
                        return true;
                    }
                }
            }
            System.out.println("Username or password was not recognized. Attempts left: " + (3 - attempt));
        }
        System.out.println("Too many failed attempts. Exiting.");
        return false;
    }

    private static void menu() throws SQLException {
        while (true) {
            System.out.println("\n--- Student Management | " + signedInAs + " ---");
            System.out.println("1. List students\n2. Search students\n3. Add student\n4. Update student\n5. Delete student\n0. Sign out and exit");
            String choice = readLine("Choose: ").trim();
            try {
                switch (choice) {
                    case "1" -> listStudents();
                    case "2" -> searchStudents();
                    case "3" -> addStudent();
                    case "4" -> updateStudent();
                    case "5" -> deleteStudent();
                    case "0" -> { signedInAs = null; System.out.println("Signed out."); return; }
                    default -> System.out.println("Choose one of the listed options.");
                }
            } catch (SQLException e) { System.out.println("Could not complete that operation: " + e.getMessage()); }
        }
    }

    private static String readLine(String label) { System.out.print(label); return INPUT.nextLine(); }
    private static String readNonEmpty(String label) {
        while (true) { String value = readLine(label).trim(); if (!value.isEmpty()) return value; System.out.println("This field is required."); }
    }
    private static int readYear() {
        while (true) { try { int value = Integer.parseInt(readLine("Year (1-8): ").trim()); if (value >= 1 && value <= 8) return value; } catch (NumberFormatException ignored) {} System.out.println("Enter a whole number from 1 to 8."); }
    }
    private static void printStudents(ResultSet rs) throws SQLException {
        boolean found = false;
        System.out.printf("%-5s %-26s %-32s %-22s %s%n", "ID", "NAME", "EMAIL", "COURSE", "YEAR");
        while (rs.next()) { found = true; System.out.printf("%-5d %-26s %-32s %-22s %d%n", rs.getLong("id"), rs.getString("full_name"), rs.getString("email"), rs.getString("course"), rs.getInt("year_level")); }
        if (!found) System.out.println("No student records found.");
    }
    private static void listStudents() throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT id, full_name, email, course, year_level FROM students ORDER BY full_name"); ResultSet rs = ps.executeQuery()) { printStudents(rs); }
    }
    private static void searchStudents() throws SQLException {
        String term = readNonEmpty("Search name, email, or course: ");
        try (PreparedStatement ps = connection.prepareStatement("SELECT id, full_name, email, course, year_level FROM students WHERE full_name LIKE ? OR email LIKE ? OR course LIKE ? ORDER BY full_name")) {
            String pattern = "%" + term + "%"; ps.setString(1, pattern); ps.setString(2, pattern); ps.setString(3, pattern);
            try (ResultSet rs = ps.executeQuery()) { printStudents(rs); }
        }
    }
    private static void addStudent() throws SQLException {
        String name = readNonEmpty("Full name: "); String email = readNonEmpty("Email: ").toLowerCase(); String course = readNonEmpty("Course: "); int year = readYear();
        try (PreparedStatement ps = connection.prepareStatement("INSERT INTO students(full_name, email, course, year_level) VALUES (?, ?, ?, ?)")) {
            ps.setString(1, name); ps.setString(2, email); ps.setString(3, course); ps.setInt(4, year); ps.executeUpdate(); System.out.println("Student added.");
        } catch (SQLIntegrityConstraintViolationException e) { System.out.println("That email is already assigned to a student."); }
    }
    private static boolean studentExists(long id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT id FROM students WHERE id = ?")) { ps.setLong(1, id); try (ResultSet rs = ps.executeQuery()) { return rs.next(); } }
    }
    private static long readId() {
        while (true) { try { long id = Long.parseLong(readLine("Student ID: ").trim()); if (id > 0) return id; } catch (NumberFormatException ignored) {} System.out.println("Enter a positive numeric ID."); }
    }
    private static void updateStudent() throws SQLException {
        long id = readId(); if (!studentExists(id)) { System.out.println("Student not found."); return; }
        String name = readNonEmpty("New full name: "); String email = readNonEmpty("New email: ").toLowerCase(); String course = readNonEmpty("New course: "); int year = readYear();
        try (PreparedStatement ps = connection.prepareStatement("UPDATE students SET full_name = ?, email = ?, course = ?, year_level = ? WHERE id = ?")) {
            ps.setString(1, name); ps.setString(2, email); ps.setString(3, course); ps.setInt(4, year); ps.setLong(5, id);
            ps.executeUpdate(); System.out.println("Student updated.");
        } catch (SQLIntegrityConstraintViolationException e) { System.out.println("That email is already assigned to another student."); }
    }
    private static void deleteStudent() throws SQLException {
        long id = readId(); if (!studentExists(id)) { System.out.println("Student not found."); return; }
        if (!readLine("Delete student " + id + "? Type yes to confirm: ").trim().equalsIgnoreCase("yes")) { System.out.println("Cancelled."); return; }
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM students WHERE id = ?")) { ps.setLong(1, id); ps.executeUpdate(); System.out.println("Student deleted."); }
    }
}

