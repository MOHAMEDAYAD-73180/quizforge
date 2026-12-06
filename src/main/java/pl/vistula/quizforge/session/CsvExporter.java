package pl.vistula.quizforge.session;

import java.util.List;
import org.springframework.stereotype.Component;
import pl.vistula.quizforge.session.SessionDtos.AttemptRow;
import pl.vistula.quizforge.session.SessionDtos.SessionResults;

/**
 * Builds the results CSV. Values are quoted, and values starting with = + - @ get a leading
 * apostrophe so Excel does not run them as formulas (CSV injection protection).
 */
@Component
public class CsvExporter {

    public String export(SessionResults results) {
        StringBuilder sb = new StringBuilder("﻿"); // BOM so Excel opens UTF-8 correctly
        row(sb, List.of("Student name", "Student ID", "Score", "Max score", "Percent", "Submitted at (UTC)"));
        for (AttemptRow a : results.attempts()) {
            row(sb, List.of(a.studentName(), a.studentId(), String.valueOf(a.score()), String.valueOf(a.maxScore()),
                    String.valueOf(a.percent()), a.submittedAt().toString()));
        }
        return sb.toString();
    }

    private static void row(StringBuilder sb, List<String> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(cell(cells.get(i)));
        }
        sb.append("\r\n");
    }

    static String cell(String value) {
        String v = value == null ? "" : value;
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0 && !v.matches("-?\\d+(\\.\\d+)?")) {
            v = "'" + v;
        }
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }
}
