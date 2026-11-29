package net.officefloor.hq.app.note;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for the notes on a sheet. */
@Repository
public class NoteRepository {

    private final JdbcTemplate jdbc;

    public NoteRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    /** The notes on the sheet, newest first; with a date, only those added while today was on or before it. */
    public List<NoteResponse> list(String sheetId, LocalDate asOf) {
        if (asOf == null) {
            return jdbc.query("SELECT id, added_on, added_by, body FROM sheet_note WHERE sheet_id = ? ORDER BY id DESC",
                    NoteRepository::row, sheetId);
        }
        return jdbc.query("SELECT id, added_on, added_by, body FROM sheet_note WHERE sheet_id = ? AND added_on <= ?"
                + " ORDER BY id DESC", NoteRepository::row, sheetId, java.sql.Date.valueOf(asOf));
    }

    /** Adds the note, made on the sheet's today, and returns it as stored. */
    public NoteResponse add(String sheetId, String text, String by) {
        jdbc.update("INSERT INTO sheet_note (sheet_id, body, added_by, added_on) SELECT ?, ?, ?, today FROM sheet WHERE id = ?",
                sheetId, text, by, sheetId);
        return jdbc.queryForObject("SELECT id, added_on, added_by, body FROM sheet_note WHERE sheet_id = ?"
                + " ORDER BY id DESC FETCH FIRST 1 ROWS ONLY", NoteRepository::row, sheetId);
    }

    private static NoteResponse row(ResultSet rs, int n) throws SQLException {
        return new NoteResponse(rs.getLong(1), rs.getDate(2).toLocalDate().toString(), rs.getString(3), rs.getString(4));
    }
}
