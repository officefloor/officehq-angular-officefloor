package net.officefloor.hq.app.rate;

import java.sql.Date;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The stored rates: per sheet, per grade, one per from-date (a null from-date: from the start). */
@Service
public class RateStore {

    private final JdbcTemplate jdbc;
    private final net.officefloor.hq.app.sheet.SheetStore sheets;

    public RateStore(JdbcTemplate jdbc, net.officefloor.hq.app.sheet.SheetStore sheets) {
        this.jdbc = jdbc;
        this.sheets = sheets;
    }

    /** The sheet's rates, by grade then from-date (the one from the start first). */
    public List<Rate> list(String sheetId) {
        return jdbc.query("SELECT grade, rate, from_date, to_date FROM grade_rate WHERE sheet_id = ? "
                + "ORDER BY grade, from_date NULLS FIRST",
                (rs, i) -> {
                    Date from = rs.getDate(3);
                    Date to = rs.getDate(4);
                    return new Rate(rs.getString(1), rs.getBigDecimal(2).setScale(2).toPlainString(),
                            from == null ? null : from.toLocalDate().toString(),
                            to == null ? null : to.toLocalDate().toString());
                }, sheetId);
    }

    /** Set a grade's rate from a date, replacing any rate of that grade from that same date
     * (its to-date included). */
    public Rate set(String sheetId, RateFields fields) {
        Date from = fields.from() == null ? null : Date.valueOf(fields.from());
        Date to = fields.to() == null ? null : Date.valueOf(fields.to());
        int n = jdbc.update("UPDATE grade_rate SET rate = ?, to_date = ? WHERE sheet_id = ? AND grade = ? "
                + "AND from_date IS NOT DISTINCT FROM ?", fields.rate(), to, sheetId, fields.grade(), from);
        if (n == 0) {
            jdbc.update("INSERT INTO grade_rate (sheet_id, grade, rate, from_date, to_date) VALUES (?, ?, ?, ?, ?)",
                    sheetId, fields.grade(), fields.rate(), from, to);
        }
        jdbc.update("INSERT INTO grade_rate_history (sheet_id, grade, rate, from_date, to_date, made_on) "
                + "VALUES (?, ?, ?, ?, ?, ?)", sheetId, fields.grade(), fields.rate(), from, to,
                Date.valueOf(sheets.today(sheetId)));
        return new Rate(fields.grade(), fields.rate().toPlainString(),
                fields.from() == null ? null : fields.from().toString(),
                fields.to() == null ? null : fields.to().toString());
    }

    /** Remove every rate (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM grade_rate");
        jdbc.update("DELETE FROM grade_rate_history");
    }
}
