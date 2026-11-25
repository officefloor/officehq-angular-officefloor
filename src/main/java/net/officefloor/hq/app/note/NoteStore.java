package net.officefloor.hq.app.note;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each sheet's notes. */
@Repository
public class NoteStore {

    private final JdbcTemplate jdbc;

    public NoteStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's notes, newest first; with {@code on}, only those added while the sheet's today was
     *  on or before it. */
    public List<Note> list(String sheetId, LocalDate on) {
        String sql = "SELECT id, added_on, added_by, text FROM sheet_note WHERE sheet_id = ?"
                + (on == null ? "" : " AND added_on <= ?") + " ORDER BY id DESC";
        Object[] args = on == null ? new Object[] { sheetId } : new Object[] { sheetId, Date.valueOf(on) };
        return jdbc.query(sql, (rs, i) -> new Note(rs.getLong(1), rs.getDate(2).toLocalDate().toString(),
                rs.getString(3), rs.getString(4)), args);
    }

    /** Add a note, dated the sheet's today. */
    public void add(String sheetId, String text, String user, LocalDate today) {
        jdbc.update("INSERT INTO sheet_note (sheet_id, text, added_by, added_on) VALUES (?, ?, ?, ?)", sheetId, text,
                user, Date.valueOf(today));
    }
}
