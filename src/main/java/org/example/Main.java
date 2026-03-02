package org.example;

import com.opencsv.CSVWriter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        Database.init();
        Scanner sc = new Scanner(System.in);

        while (true) {
            System.out.println("""
                
                === MENU ===
                1) Import PDF -> DB
                2) Search by name
                3) Search by university code
                4) Filter by магистратура түрі (ҒП / Бейіндік)
                5) Stats (basic)
                
                6) Search by score range (e.g., 30–35)
                7) Average score by university
                8) Average score by магистратура түрі
                9) Top-5 universities by students count
                10) Export query result to CSV
                
                0) Exit
                """);
            System.out.print("> ");
            String cmd = sc.nextLine().trim();

            switch (cmd) {
                case "1" -> importPdfToDb(sc);
                case "2" -> searchByName(sc);
                case "3" -> searchByUniversity(sc);
                case "4" -> filterByMagType(sc);
                case "5" -> statsBasic();

                case "6" -> searchByScoreRange(sc);
                case "7" -> avgScoreByUniversity(sc);
                case "8" -> avgScoreByMagType();
                case "9" -> top5UniversitiesByCount();
                case "10" -> exportToCsvMenu(sc);

                case "0" -> { return; }
                default -> System.out.println("Белгісіз команда.");
            }
        }
    }

    // ========= 1) IMPORT =========

    private static void importPdfToDb(Scanner sc) {
        System.out.print("PDF файл аты (default: grant.pdf): ");
        String pdfPath = sc.nextLine().trim();
        if (pdfPath.isEmpty()) pdfPath = "grant.pdf";

        File pdfFile = new File(pdfPath);
        if (!pdfFile.exists()) {
            System.out.println("Файл табылмады: " + pdfFile.getAbsolutePath());
            return;
        }

        System.out.print("DB тазалаймыз ба? (y/n, default y): ");
        String ans = sc.nextLine().trim().toLowerCase();
        boolean clearBefore = ans.isEmpty() || ans.equals("y") || ans.equals("yes");

        try (PDDocument doc = PDDocument.load(pdfFile)) {
            String text = new PDFTextStripper().getText(doc);

            List<GrantParser.Student> students = GrantParser.parseText(text);

            if (clearBefore) Database.clearAll();
            StudentRepository.insertAll(students);

            System.out.println("OK: DB-ға енгізілді. Жазба саны = " + students.size());

        } catch (IOException e) {
            System.out.println("PDF оқу қатесі: " + e.getMessage());
        }
    }

    // ========= 2) SEARCH BY NAME (case-insensitive for Cyrillic workaround) =========

    private static void searchByName(Scanner sc) {
        System.out.print("Аты (немесе бөлігі): ");
        String q = sc.nextLine().trim();

        // SQLite LOWER() кириллицаға толық жұмыс істемейді,
        // сондықтан upper/lower нұсқаларымен LIKE жасаймыз:
        String qUpper = q.toUpperCase();
        String qLower = q.toLowerCase();

        String sql = """
            SELECT full_name, score, university_code, spec_code, mag_type
            FROM students
            WHERE full_name LIKE ? OR full_name LIKE ?
            ORDER BY score DESC
            LIMIT 50;
        """;

        int count = 0;

        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, "%" + qUpper + "%");
            ps.setString(2, "%" + qLower + "%");

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    count++;
                    System.out.printf("%s | %d | %s | %s | %s%n",
                            rs.getString("full_name"),
                            rs.getInt("score"),
                            rs.getString("university_code"),
                            rs.getString("spec_code"),
                            rs.getString("mag_type"));
                }
            }

            if (count == 0) System.out.println("Нәтиже табылмады (0).");
            else System.out.println("Табылды: " + count + " (max 50)");

        } catch (SQLException e) {
            System.out.println("Search error: " + e.getMessage());
        }
    }

    // ========= 3) SEARCH BY UNIVERSITY CODE =========

    private static void searchByUniversity(Scanner sc) {
        System.out.print("Универ коды (мыс: 013) немесе бөлігі: ");
        String q = sc.nextLine().trim();

        String sql = """
            SELECT university_code, COUNT(*) AS cnt
            FROM students
            WHERE university_code LIKE ?
            GROUP BY university_code
            ORDER BY cnt DESC;
        """;

        int count = 0;

        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, "%" + q + "%");

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    count++;
                    System.out.printf("%s -> %d студент%n",
                            rs.getString("university_code"),
                            rs.getInt("cnt"));
                }
            }

            if (count == 0) System.out.println("Нәтиже табылмады (0).");

        } catch (SQLException e) {
            System.out.println("Uni search error: " + e.getMessage());
        }
    }

    // ========= 4) FILTER BY MAG TYPE =========

    private static void filterByMagType(Scanner sc) {
        System.out.println("1) Магистратура (Ғылыми-педагогикалық)");
        System.out.println("2) Бейіндік магистратура");
        System.out.print("> ");
        String t = sc.nextLine().trim();

        String mag = switch (t) {
            case "1" -> "Магистратура (Ғылыми-педагогикалық)";
            case "2" -> "Бейіндік магистратура";
            default -> "";
        };

        if (mag.isEmpty()) {
            System.out.println("Қате таңдау.");
            return;
        }

        String sql = """
            SELECT full_name, score, university_code, spec_code
            FROM students
            WHERE mag_type = ?
            ORDER BY score DESC
            LIMIT 50;
        """;

        int count = 0;

        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, mag);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    count++;
                    System.out.printf("%s | %d | %s | %s%n",
                            rs.getString("full_name"),
                            rs.getInt("score"),
                            rs.getString("university_code"),
                            rs.getString("spec_code"));
                }
            }

            if (count == 0) System.out.println("Нәтиже табылмады (0).");
            else System.out.println("Табылды: " + count + " (max 50)");

        } catch (SQLException e) {
            System.out.println("Filter error: " + e.getMessage());
        }
    }

    // ========= 5) BASIC STATS =========

    private static void statsBasic() {
        String totalSql = "SELECT COUNT(*) AS total FROM students;";
        String byUniSql = """
            SELECT university_code, COUNT(*) AS cnt
            FROM students
            GROUP BY university_code
            ORDER BY cnt DESC
            LIMIT 10;
        """;
        String byMagSql = """
            SELECT mag_type, COUNT(*) AS cnt
            FROM students
            GROUP BY mag_type
            ORDER BY cnt DESC;
        """;

        try (Connection c = Database.connect();
             Statement st = c.createStatement()) {

            try (ResultSet rs = st.executeQuery(totalSql)) {
                if (rs.next()) System.out.println("Жалпы студент саны: " + rs.getInt("total"));
            }

            System.out.println("\nTOP-10 Универ бойынша:");
            try (ResultSet rs = st.executeQuery(byUniSql)) {
                while (rs.next()) {
                    System.out.printf("%s -> %d%n", rs.getString("university_code"), rs.getInt("cnt"));
                }
            }

            System.out.println("\nМагистратура түрі бойынша:");
            try (ResultSet rs = st.executeQuery(byMagSql)) {
                while (rs.next()) {
                    System.out.printf("%s -> %d%n", rs.getString("mag_type"), rs.getInt("cnt"));
                }
            }

        } catch (SQLException e) {
            System.out.println("Stats error: " + e.getMessage());
        }
    }

    // ========= 6) SEARCH BY SCORE RANGE =========

    private static void searchByScoreRange(Scanner sc) {
        try {
            System.out.print("Min score: ");
            int min = Integer.parseInt(sc.nextLine().trim());
            System.out.print("Max score: ");
            int max = Integer.parseInt(sc.nextLine().trim());

            if (min > max) {
                System.out.println("Қате: min > max");
                return;
            }

            String sql = """
                SELECT full_name, score, university_code, spec_code, mag_type
                FROM students
                WHERE score BETWEEN ? AND ?
                ORDER BY score DESC
                LIMIT 100;
            """;

            int count = 0;

            try (Connection c = Database.connect();
                 PreparedStatement ps = c.prepareStatement(sql)) {

                ps.setInt(1, min);
                ps.setInt(2, max);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        count++;
                        System.out.printf("%s | %d | %s | %s | %s%n",
                                rs.getString("full_name"),
                                rs.getInt("score"),
                                rs.getString("university_code"),
                                rs.getString("spec_code"),
                                rs.getString("mag_type"));
                    }
                }

                if (count == 0) System.out.println("Нәтиже табылмады (0).");
                else System.out.println("Табылды: " + count + " (max 100)");

            }

        } catch (NumberFormatException e) {
            System.out.println("Сан енгізу керек.");
        } catch (SQLException e) {
            System.out.println("Range search error: " + e.getMessage());
        }
    }

    // ========= 7) AVG SCORE BY UNIVERSITY =========

    private static void avgScoreByUniversity(Scanner sc) {
        System.out.println("1) Show ALL universities average score");
        System.out.println("2) Show only ONE university (enter code)");
        System.out.print("> ");
        String mode = sc.nextLine().trim();

        try (Connection c = Database.connect()) {

            if (mode.equals("2")) {
                System.out.print("University code (e.g., 013): ");
                String uni = sc.nextLine().trim();

                String sql = """
                    SELECT university_code, ROUND(AVG(score), 2) AS avg_score, COUNT(*) AS cnt
                    FROM students
                    WHERE university_code = ?
                    GROUP BY university_code;
                """;

                try (PreparedStatement ps = c.prepareStatement(sql)) {
                    ps.setString(1, uni);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            System.out.printf("%s | avg=%.2f | cnt=%d%n",
                                    rs.getString("university_code"),
                                    rs.getDouble("avg_score"),
                                    rs.getInt("cnt"));
                        } else {
                            System.out.println("Табылмады (0).");
                        }
                    }
                }

            } else {
                String sql = """
                    SELECT university_code, ROUND(AVG(score), 2) AS avg_score, COUNT(*) AS cnt
                    FROM students
                    GROUP BY university_code
                    ORDER BY avg_score DESC;
                """;

                try (Statement st = c.createStatement();
                     ResultSet rs = st.executeQuery(sql)) {

                    while (rs.next()) {
                        System.out.printf("%s | avg=%.2f | cnt=%d%n",
                                rs.getString("university_code"),
                                rs.getDouble("avg_score"),
                                rs.getInt("cnt"));
                    }
                }
            }

        } catch (SQLException e) {
            System.out.println("Avg uni error: " + e.getMessage());
        }
    }

    // ========= 8) AVG SCORE BY MAG TYPE =========

    private static void avgScoreByMagType() {
        String sql = """
            SELECT mag_type, ROUND(AVG(score), 2) AS avg_score, COUNT(*) AS cnt
            FROM students
            GROUP BY mag_type
            ORDER BY avg_score DESC;
        """;

        try (Connection c = Database.connect();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            while (rs.next()) {
                System.out.printf("%s | avg=%.2f | cnt=%d%n",
                        rs.getString("mag_type"),
                        rs.getDouble("avg_score"),
                        rs.getInt("cnt"));
            }

        } catch (SQLException e) {
            System.out.println("Avg mag error: " + e.getMessage());
        }
    }

    // ========= 9) TOP-5 UNIVERSITIES BY COUNT =========

    private static void top5UniversitiesByCount() {
        String sql = """
            SELECT university_code, COUNT(*) AS cnt
            FROM students
            GROUP BY university_code
            ORDER BY cnt DESC
            LIMIT 5;
        """;

        try (Connection c = Database.connect();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            System.out.println("=== TOP-5 universities by students count ===");
            while (rs.next()) {
                System.out.printf("%s -> %d%n", rs.getString("university_code"), rs.getInt("cnt"));
            }

        } catch (SQLException e) {
            System.out.println("Top-5 error: " + e.getMessage());
        }
    }

    private static void exportToCsvMenu(Scanner sc) {
        System.out.println("""
            Export mode:
            1) Export ALL students
            2) Export by university code
            3) Export by score range
            """);
        System.out.print("> ");
        String mode = sc.nextLine().trim();

        String sql;
        Object[] params;

        try {
            if (mode.equals("2")) {
                System.out.print("University code (e.g., 013): ");
                String uni = sc.nextLine().trim();
                sql = """
                    SELECT spec_code, spec_name, order_no, tjk, full_name, score, university_code, mag_type
                    FROM students
                    WHERE university_code = ?
                    ORDER BY score DESC;
                """;
                params = new Object[]{uni};
            } else if (mode.equals("3")) {
                System.out.print("Min score: ");
                int min = Integer.parseInt(sc.nextLine().trim());
                System.out.print("Max score: ");
                int max = Integer.parseInt(sc.nextLine().trim());
                if (min > max) {
                    System.out.println("Қате: min > max");
                    return;
                }
                sql = """
                    SELECT spec_code, spec_name, order_no, tjk, full_name, score, university_code, mag_type
                    FROM students
                    WHERE score BETWEEN ? AND ?
                    ORDER BY score DESC;
                """;
                params = new Object[]{min, max};
            } else {
                sql = """
                    SELECT spec_code, spec_name, order_no, tjk, full_name, score, university_code, mag_type
                    FROM students
                    ORDER BY score DESC;
                """;
                params = new Object[]{};
            }

            exportQueryToCsv(sql, params);

        } catch (NumberFormatException e) {
            System.out.println("Сан енгізу керек.");
        }
    }

    private static void exportQueryToCsv(String sql, Object[] params) {
        String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String fileName = "export_" + ts + ".csv";

        try (Connection c = Database.connect();
             PreparedStatement ps = c.prepareStatement(sql)) {

            for (int i = 0; i < params.length; i++) {
                Object p = params[i];
                if (p instanceof Integer) ps.setInt(i + 1, (Integer) p);
                else ps.setString(i + 1, String.valueOf(p));
            }

            try (ResultSet rs = ps.executeQuery();
                 CSVWriter writer = new CSVWriter(new FileWriter(fileName))) {

                // header
                String[] header = {"spec_code", "spec_name", "order_no", "tjk", "full_name", "score", "university_code", "mag_type"};
                writer.writeNext(header);

                int count = 0;
                while (rs.next()) {
                    String[] row = new String[]{
                            rs.getString("spec_code"),
                            rs.getString("spec_name"),
                            String.valueOf(rs.getInt("order_no")),
                            rs.getString("tjk"),
                            rs.getString("full_name"),
                            String.valueOf(rs.getInt("score")),
                            rs.getString("university_code"),
                            rs.getString("mag_type")
                    };
                    writer.writeNext(row);
                    count++;
                }

                writer.flush();
                System.out.println("CSV Export OK: " + fileName);
                System.out.println("Rows: " + count);
            }

        } catch (SQLException e) {
            System.out.println("Export SQL error: " + e.getMessage());
        } catch (IOException e) {
            System.out.println("Export IO error: " + e.getMessage());
        }
    }
}