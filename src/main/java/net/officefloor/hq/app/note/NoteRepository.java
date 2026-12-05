package net.officefloor.hq.app.note;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's notes. */
@Repository
public class NoteRepository {

    private final JdbcTemplate jdbc;

    public NoteRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's notes, newest first; with an as-of date, only those added on or before it. */
    public List<Note> list(String sheetId, LocalDate asOf) {
        String sql = "SELECT sheet_id, added_on, added_by, text FROM sheet_note WHERE sheet_id = ?"
                + (asOf == null ? "" : " AND added_on <= ?") + " ORDER BY id DESC";
        Object[] args = asOf == null ? new Object[] { sheetId } : new Object[] { sheetId, Date.valueOf(asOf) };
        return jdbc.query(sql, (rs, i) -> new Note(rs.getString(1), rs.getDate(2).toLocalDate().toString(),
                rs.getString(3), rs.getString(4)), args);
    }

    /** Adds the note to the sheet. */
    public void add(Note n) {
        jdbc.update("INSERT INTO sheet_note (sheet_id, added_on, added_by, text) VALUES (?, ?, ?, ?)",
                n.sheetId(), Date.valueOf(LocalDate.parse(n.addedOn())), n.addedBy(), n.text());
    }
}
