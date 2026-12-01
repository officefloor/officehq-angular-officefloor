package net.officefloor.hq.app.note;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** The sheet's notes. */
@Repository
public class NoteRepository {
    private final JdbcTemplate jdbc;

    public NoteRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void add(String sheetId, LocalDate addedOn, String addedBy, String text) {
        jdbc.update("INSERT INTO sheet_note (sheet_id, added_on, added_by, text) VALUES (?, ?, ?, ?)", sheetId,
                Date.valueOf(addedOn), addedBy, text);
    }

    /** The sheet's notes, newest first; with a date, only those added while the sheet's today was on or before it. */
    public List<NoteResponse> list(String sheetId, LocalDate upTo) {
        String sql = "SELECT id, added_on, added_by, text FROM sheet_note WHERE sheet_id = ?"
                + (upTo == null ? "" : " AND added_on <= ?") + " ORDER BY id DESC";
        Object[] args = upTo == null ? new Object[] { sheetId } : new Object[] { sheetId, Date.valueOf(upTo) };
        return jdbc.query(sql, (rs, n) -> new NoteResponse(rs.getLong("id"),
                rs.getDate("added_on").toLocalDate().toString(), rs.getString("added_by"), rs.getString("text")),
                args);
    }
}
