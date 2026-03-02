package org.example;

import java.sql.*;

public class Database {
    // DB файл жобаның ішінде пайда болады
    private static final String URL = "jdbc:sqlite:grants.db";

    public static Connection connect() throws SQLException {
        return DriverManager.getConnection(URL);
    }

    public static void init() {
        String sql = """
            CREATE TABLE IF NOT EXISTS students (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                spec_code TEXT,
                spec_name TEXT,
                order_no INTEGER,
                tjk TEXT,
                full_name TEXT,
                score INTEGER,
                university_code TEXT,
                mag_type TEXT
            );
        """;

        try (Connection c = connect();
             Statement st = c.createStatement()) {
            st.execute(sql);
        } catch (SQLException e) {
            throw new RuntimeException("DB init error: " + e.getMessage(), e);
        }
    }

    public static void clearAll() {
        try (Connection c = connect();
             Statement st = c.createStatement()) {
            st.execute("DELETE FROM students;");
        } catch (SQLException e) {
            throw new RuntimeException("DB clear error: " + e.getMessage(), e);
        }
    }
}