package org.example;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GrantParser {

    public static class Student {
        public String specCode;
        public String specName;
        public String order;
        public String tjk;
        public String fullName;
        public String score;
        public String universityCode;
        public String magType; // 2 түр: ҒП / Бейіндік

        public Student(String specCode, String specName, String order, String tjk,
                       String fullName, String score, String universityCode, String magType) {
            this.specCode = specCode;
            this.specName = specName;
            this.order = order;
            this.tjk = tjk;
            this.fullName = fullName;
            this.score = score;
            this.universityCode = universityCode;
            this.magType = magType;
        }

        public String[] toCsvRow() {
            return new String[]{specCode, specName, order, tjk, fullName, score, universityCode, magType};
        }
    }

    public static List<Student> parseText(String text) {
        List<Student> students = new ArrayList<>();

        String cleanText = text.replace("\"", " ").replace("\r", "");
        String[] lines = cleanText.split("\n");

        String currentSpecCode = "Белгісіз";
        String currentSpecName = "Белгісіз";
        String currentMagType = "Белгісіз магистратура";

        Pattern specPattern = Pattern.compile("([MМ]\\d{3})\\s*-\\s*(.*)");

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;

            // 1) Магистратура түрін анықтау
            String u = line.toUpperCase(Locale.ROOT);

            // Қазақша
            if (u.contains("ҒЫЛЫМИ") && u.contains("МАГИСТ") && (u.contains("ПЕД") || u.contains("ПЕДАГОГ"))) {
                currentMagType = "Магистратура (Ғылыми-педагогикалық)";
                continue;
            }
            if (u.contains("БЕЙІН") && u.contains("МАГИСТ")) {
                currentMagType = "Бейіндік магистратура";
                continue;
            }

            // Орысша (егер PDF орысша болса)
            if (u.contains("НАУЧ") && u.contains("МАГИСТ") && u.contains("ПЕД")) {
                currentMagType = "Магистратура (Ғылыми-педагогикалық)";
                continue;
            }
            if ((u.contains("ПРОФИЛ") || u.contains("ПРОФИЛЬ")) && u.contains("МАГИСТ")) {
                currentMagType = "Бейіндік магистратура";
                continue;
            }

            // 2) Мамандылық (M066 - ...)
            Matcher specMatcher = specPattern.matcher(line);
            if (specMatcher.find()) {
                currentSpecCode = specMatcher.group(1).replace('М', 'M');
                currentSpecName = specMatcher.group(2).trim();
                continue;
            }

            // 3) Студент жазбасы: "№ ТЖК(8 цифр) ...", score + uni соңында
            if (line.matches("^\\d+\\s+\\d{8}.*")) {
                String[] firstLineParts = line.split("\\s+");
                String order = firstLineParts[0];
                String tjk = firstLineParts[1];

                StringBuilder fullNameBuilder = new StringBuilder();
                for (int k = 2; k < firstLineParts.length; k++) {
                    fullNameBuilder.append(firstLineParts[k]).append(' ');
                }

                String score = "";
                String uniCode = "";
                int j = i;

                // Егер дәл сол жолда score + uni бар болса
                if (line.matches(".*\\d{1,3}\\s+\\d{3}$")) {
                    score = firstLineParts[firstLineParts.length - 2];
                    uniCode = firstLineParts[firstLineParts.length - 1];

                    String tempName = fullNameBuilder.toString().trim();
                    int lastScorePos = tempName.lastIndexOf(score);
                    if (lastScorePos > 0) tempName = tempName.substring(0, lastScorePos).trim();
                    fullNameBuilder = new StringBuilder(tempName);

                } else {
                    // Келесі жолдардан score + uni табу
                    while (++j < lines.length) {
                        String nextLine = lines[j].trim();
                        if (nextLine.isEmpty()) continue;

                        // келесі студент басталса тоқтаймыз
                        if (nextLine.matches("^\\d+\\s+\\d{8}.*")) break;

                        if (nextLine.matches(".*\\d{1,3}\\s+\\d{3}$")) {
                            String[] nextLineParts = nextLine.split("\\s+");
                            for (int k = 0; k < nextLineParts.length - 2; k++) {
                                fullNameBuilder.append(nextLineParts[k]).append(' ');
                            }
                            score = nextLineParts[nextLineParts.length - 2];
                            uniCode = nextLineParts[nextLineParts.length - 1];
                            i = j;
                            break;
                        } else {
                            fullNameBuilder.append(nextLine).append(' ');
                        }
                    }
                }

                if (!score.isEmpty()) {
                    students.add(new Student(
                            currentSpecCode,
                            currentSpecName,
                            order,
                            tjk,
                            fullNameBuilder.toString().replaceAll("\\s+", " ").trim(),
                            score,
                            uniCode,
                            currentMagType
                    ));
                }
            }
        }

        return students;
    }
}