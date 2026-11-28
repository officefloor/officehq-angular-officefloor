package net.officefloor.hq.app.note;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's notes. */
@Repository
public class SheetNoteRepository {

    private final JdbcTemplate jdbc;

    public SheetNoteRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's notes, newest first. */
    public List<SheetNote> list(String sheetId) {
        return jdbc.query("SELECT id, added_on, added_by, text FROM sheet_note WHERE sheet_id = ? ORDER BY id DESC",
                (rs, i) -> new SheetNote(rs.getLong(1), rs.getDate(2).toLocalDate().toString(), rs.getString(3),
                        rs.getString(4)),
                sheetId);
    }

    /** Add a note made by a user on the given day. */
    public void add(String sheetId, LocalDate on, String by, String text) {
        jdbc.update("INSERT INTO sheet_note (sheet_id, added_on, added_by, text) VALUES (?, ?, ?, ?)",
                sheetId, java.sql.Date.valueOf(on), by, text);
    }
}
