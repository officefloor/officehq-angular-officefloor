package net.officefloor.hq.app.period;

import java.sql.Date;
import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The stored periods: per sheet, names unique, no two overlapping; listed by from-date. */
@Service
public class PeriodStore {

    private final JdbcTemplate jdbc;
    private final SheetStore sheets;

    public PeriodStore(JdbcTemplate jdbc, SheetStore sheets) {
        this.jdbc = jdbc;
        this.sheets = sheets;
    }

    public List<Period> list(String sheetId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? ORDER BY from_date",
                PeriodStore::row, sheetId);
    }

    private static final String COLUMNS = "name, from_date, to_date, closed, closed_total";

    private static Period row(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        java.math.BigDecimal total = rs.getBigDecimal(5);
        return new Period(rs.getString(1), rs.getDate(2).toLocalDate().toString(),
                rs.getDate(3).toLocalDate().toString(), rs.getBoolean(4),
                total == null ? null : total.setScale(2).toPlainString());
    }

    /** The period, locked for closing; refused when there is no such period or it is already closed. */
    public Period lockForClose(String sheetId, String name) throws InvalidSheetRequestException {
        List<Period> found = jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND name = ? FOR UPDATE",
                PeriodStore::row, sheetId, name);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException("No such period on this sheet.");
        }
        if (found.get(0).closed()) {
            throw new InvalidSheetRequestException("Period " + name + " is already closed.");
        }
        return found.get(0);
    }

    /** Mark a period closed with its due-total fixed. */
    public Period close(String sheetId, Period period, java.math.BigDecimal total) {
        jdbc.update("UPDATE period SET closed = TRUE, closed_total = ? WHERE sheet_id = ? AND name = ?", total,
                sheetId, period.name());
        return new Period(period.name(), period.from(), period.to(), true, total.setScale(2).toPlainString());
    }

    /** The period, locked for reopening; refused when there is no such period or it is not closed. */
    public Period lockForReopen(String sheetId, String name) throws InvalidSheetRequestException {
        List<Period> found = jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND name = ? FOR UPDATE",
                PeriodStore::row, sheetId, name);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException("No such period on this sheet.");
        }
        if (!found.get(0).closed()) {
            throw new InvalidSheetRequestException("Period " + name + " is not closed.");
        }
        return found.get(0);
    }

    /** Mark a period open again: its due-total is live once more. */
    public Period reopen(String sheetId, Period period) {
        jdbc.update("UPDATE period SET closed = FALSE, closed_total = NULL WHERE sheet_id = ? AND name = ?", sheetId,
                period.name());
        return new Period(period.name(), period.from(), period.to(), false, null);
    }

    /**
     * Refuse a change to a claim dated on the given date when that date lies inside a closed period
     * (the period row is locked so a close at the same moment waits for the change, or the change for it).
     */
    public void refuseIfClosed(String sheetId, java.time.LocalDate date) throws InvalidSheetRequestException {
        List<Period> found = jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND from_date <= ? "
                + "AND to_date >= ? FOR UPDATE", PeriodStore::row, sheetId, Date.valueOf(date), Date.valueOf(date));
        for (Period p : found) {
            if (p.closed()) {
                throw new InvalidSheetRequestException("Period " + p.name() + " is closed: claims dated in it cannot change.");
            }
        }
    }

    /** Add a period; refused (nothing written) when its name is taken or its dates overlap another's. */
    public Period add(String sheetId, PeriodFields fields) throws InvalidSheetRequestException {
        sheets.today(sheetId); // the sheet row exists; lock it so periods added at once wait for each other
        jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", (rs, i) -> rs.getString(1), sheetId);
        Integer named = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND name = ?",
                Integer.class, sheetId, fields.name());
        if (named != null && named > 0) {
            throw new InvalidSheetRequestException("A period named " + fields.name() + " already exists.");
        }
        List<String> overlaps = jdbc.query("SELECT name FROM period WHERE sheet_id = ? AND from_date <= ? "
                + "AND to_date >= ? ORDER BY from_date", (rs, i) -> rs.getString(1), sheetId,
                Date.valueOf(fields.to()), Date.valueOf(fields.from()));
        if (!overlaps.isEmpty()) {
            throw new InvalidSheetRequestException("The dates overlap period " + overlaps.get(0) + ".");
        }
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date) VALUES (?, ?, ?, ?)", sheetId,
                fields.name(), Date.valueOf(fields.from()), Date.valueOf(fields.to()));
        return new Period(fields.name(), fields.from().toString(), fields.to().toString(), false, null);
    }

    /** Remove every period (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM period");
    }
}
