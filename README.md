# Student Management System

A Java 17 console application for managing student records in MySQL. It supports administrator sign-in, student listing and search, and create, update, and delete operations.

## Requirements

- Java 17 or newer
- Maven 3.8+
- MySQL 8+

## Run it

1. Create the database in MySQL:

   ```sql
   CREATE DATABASE student_management CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```

2. Set database connection values in your environment. The defaults are `DB_URL=jdbc:mysql://localhost:3306/student_management?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC`, `DB_USER=root`, and an empty `DB_PASSWORD`.

   PowerShell example:

   ```powershell
   $env:DB_URL = "jdbc:mysql://localhost:3306/student_management?serverTimezone=UTC"
   $env:DB_USER = "your_mysql_user"
   $env:DB_PASSWORD = "your_mysql_password"
   ```

3. Start the application:

   ```sh
   mvn compile exec:java
   ```

   The app creates its `users` and `students` tables when it first connects. On first run, it asks you to create an administrator. Password input is hidden in a normal terminal; IDE consoles that do not support password input may display it while typing.

## Authentication and request flow

This is a console application, so it has no HTTP requests, browser cookies, OAuth flow, or bearer tokens.

1. The program opens a JDBC connection to the configured MySQL database.
2. It ensures the `users` and `students` tables exist. If there are no user rows, the first-run setup prompts for an administrator username and password.
3. The application hashes the password with BCrypt (work factor 12) and stores only the resulting hash in `users.password_hash`.
4. At sign-in, a prepared SQL query looks up the username. BCrypt compares the submitted password with the saved hash. The plaintext password is not queried from or saved to the database.
5. After successful sign-in, the process keeps the username in memory as its signed-in state and displays the management menu. The user has to authenticate again after the program exits.
6. All student operations use JDBC prepared statements. The database username and password are read from `DB_USER` and `DB_PASSWORD`, not committed to this repository.

GitHub credentials used to connect this repository are handled by the GitHub integration. They are not part of this application and are not stored in its source files.

## Data model

- `users`: unique username and BCrypt password hash.
- `students`: unique email, full name, course, year level (1–8), and creation timestamp.

## Notes

- The first account created is the administrator. This starter app does not include role separation or in-app user management.
- Keep database credentials outside source control. For production, use a dedicated database user with only the permissions the app needs, require encrypted MySQL connections, and manage secrets through your deployment platform.
- Use a strong MySQL password and back up the database regularly.
