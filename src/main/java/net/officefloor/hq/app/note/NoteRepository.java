package net.officefloor.hq.app.note;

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

    /**
     * The sheet's notes added while its today was on or before the sheet's today now (as of a date, that date), newest
     * first.
     */
    public List<Note> notes(String sheetId) {
        return jdbc.query("SELECT n.id, n.added_on, n.added_by, n.text FROM sheet_note n JOIN sheet s ON s.id = n.sheet_id"
                + " WHERE n.sheet_id = ? AND n.added_on <= s.today ORDER BY n.id DESC",
                (rs, i) -> new Note(rs.getLong(1), rs.getObject(2, java.time.LocalDate.class).toString(), rs.getString(3),
                        rs.getString(4)),
                sheetId);
    }

    /** Add a note stamped with the sheet's today. */
    public void add(String sheetId, String user, String text) {
        jdbc.update("INSERT INTO sheet_note (sheet_id, added_on, added_by, text)"
                + " SELECT id, today, ?, ? FROM sheet WHERE id = ?", user, text, sheetId);
    }
}
