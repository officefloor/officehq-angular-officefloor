package net.officefloor.hq.app.note;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The stored notes of each sheet, listed newest first. */
@Service
public class NoteStore {

    private final JdbcTemplate jdbc;

    public NoteStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's notes, newest first. */
    public List<Note> list(String sheetId) {
        return jdbc.query("SELECT seq, added_on, added_by, text FROM sheet_note WHERE sheet_id = ? ORDER BY seq DESC",
                (rs, i) -> new Note(rs.getLong(1), rs.getDate(2).toLocalDate().toString(), rs.getString(3),
                        rs.getString(4)),
                sheetId);
    }

    /** Add a note, dated the sheet's today. */
    public Note add(String sheetId, LocalDate today, String by, String text) {
        Long seq = jdbc.queryForObject("SELECT COALESCE(MAX(seq), 0) + 1 FROM sheet_note WHERE sheet_id = ?",
                Long.class, sheetId);
        jdbc.update("INSERT INTO sheet_note (sheet_id, seq, added_on, added_by, text) VALUES (?, ?, ?, ?, ?)",
                sheetId, seq, Date.valueOf(today), by, text);
        return new Note(seq, today.toString(), by, text);
    }
}
