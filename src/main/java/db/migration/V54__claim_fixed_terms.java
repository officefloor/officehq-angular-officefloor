package db.migration;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * A claim keeps the terms in business days its due-by was fixed with, so the due-by can be worked out
 * again over the sheet's holidays (a holiday added later re-fixes it). Claims already stored take the
 * terms their due-by was fixed with by V48: the person's own terms, else those of the person's grade in
 * force on the claim's date, else the sheet's terms in force then (14 before any).
 */
public class V54__claim_fixed_terms extends BaseJavaMigration {

    private record Row(long id, String sheetId, long personId, LocalDate date) {
    }

    @Override
    public void migrate(Context context) throws Exception {
        Connection con = context.getConnection();
        try (PreparedStatement ps = con.prepareStatement("ALTER TABLE claim ADD COLUMN fixed_terms INT")) {
            ps.execute();
        }
        List<Row> rows = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement("SELECT id, sheet_id, person_id, claim_date FROM claim");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) rows.add(new Row(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getDate(4).toLocalDate()));
        }
        try (PreparedStatement claim = con.prepareStatement("UPDATE claim SET fixed_terms = ? WHERE id = ?")) {
            for (Row row : rows) {
                claim.setInt(1, terms(con, row));
                claim.setLong(2, row.id());
                claim.executeUpdate();
            }
        }
    }

    private static int terms(Connection con, Row row) throws SQLException {
        String own = first(con, "SELECT terms FROM person WHERE sheet_id = ? AND id = ?", row.sheetId(), row.personId());
        if (own != null && !own.isEmpty()) return Integer.parseInt(own);
        String grade = first(con, "SELECT grade FROM person_grade WHERE sheet_id = ? AND person_id = ?"
                + " AND (from_date IS NULL OR from_date <= ?) ORDER BY from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY",
                row.sheetId(), row.personId(), Date.valueOf(row.date()));
        if (grade != null) {
            String gradeTerms = settingOn(con, row.sheetId(), "terms-" + grade.trim(), row.date());
            if (gradeTerms != null && !gradeTerms.isEmpty()) return Integer.parseInt(gradeTerms);
        }
        String terms = settingOn(con, row.sheetId(), "terms", row.date());
        return terms == null || terms.isEmpty() ? 14 : Integer.parseInt(terms);
    }

    private static String settingOn(Connection con, String sheetId, String key, LocalDate date) throws SQLException {
        return first(con, "SELECT setting_value FROM sheet_setting_dated WHERE sheet_id = ? AND setting_key = ?"
                + " AND from_date <= ? ORDER BY from_date DESC FETCH FIRST 1 ROW ONLY", sheetId, key, Date.valueOf(date));
    }

    private static String first(Connection con, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }
}
