package org.example;

import java.sql.*;
import java.util.List;

public class StudentRepository {

    public static void insertAll(List<GrantParser.Student> students) {
        String sql = """
            INSERT INTO students(spec_code, spec_name, order_no, tjk, full_name, score, university_code, mag_type)
            VALUES(?, ?, ?, ?, ?, ?, ?, ?);
        """;

        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql)) {

            c.setAutoCommit(false);

            for (GrantParser.Student s : students) {
                ps.setString(1, s.specCode);
                ps.setString(2, s.specName);
                ps.setInt(3, Integer.parseInt(s.order));
                ps.setString(4, s.tjk);
                ps.setString(5, s.fullName);
                ps.setInt(6, Integer.parseInt(s.score));
                ps.setString(7, s.universityCode);
                ps.setString(8, s.magType);
                ps.addBatch();
            }

            ps.executeBatch();
            c.commit();

        } catch (SQLException e) {
            throw new RuntimeException("Insert error: " + e.getMessage(), e);
        }
    }
}