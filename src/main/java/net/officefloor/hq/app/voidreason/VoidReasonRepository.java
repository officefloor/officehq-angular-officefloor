package net.officefloor.hq.app.voidreason;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's list of void reasons, in the order they were added. */
@Repository
public class VoidReasonRepository {

    private final JdbcTemplate jdbc;

    public VoidReasonRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's void reasons, in the order added (none for a sheet never used). */
    public List<String> list(String sheetId) {
        return jdbc.queryForList("SELECT reason FROM void_reason WHERE sheet_id = ? ORDER BY id", String.class,
                sheetId);
    }

    /** Adds the reason; false (writing nothing) when it is already on the sheet's list. */
    public boolean add(String sheetId, String reason) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", sheetId);
        Integer found = jdbc.queryForObject("SELECT COUNT(*) FROM void_reason WHERE sheet_id = ? AND reason = ?",
                Integer.class, sheetId, reason);
        if (found != null && found > 0) return false;
        jdbc.update("INSERT INTO void_reason (sheet_id, reason) VALUES (?, ?)", sheetId, reason);
        return true;
    }
}
