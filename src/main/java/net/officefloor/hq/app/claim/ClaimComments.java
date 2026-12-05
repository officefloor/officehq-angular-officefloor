package net.officefloor.hq.app.claim;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Each claim's comments, in the order written, shown as {@code <user> on <date>: <text>} — the date the sheet's
 * today when the comment was written.
 */
@Service
public class ClaimComments {
    private final JdbcTemplate jdbc;

    public ClaimComments(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Keeps a comment on the claim by the user, written on the date. */
    public void add(String sheetId, long claimId, String user, LocalDate on, String text) {
        jdbc.update("INSERT INTO claim_comment (sheet_id, claim_id, by_user, on_date, text) VALUES (?, ?, ?, ?, ?)",
                sheetId, claimId, user == null ? "" : user, Date.valueOf(on), text);
    }

    /** The claim's comment lines, in the order written. */
    public List<String> lines(String sheetId, long claimId) {
        return jdbc.query("SELECT by_user, on_date, text FROM claim_comment WHERE sheet_id = ? AND claim_id = ?"
                + " ORDER BY id", (rs, i) -> line(rs.getString("by_user"), rs.getDate("on_date").toLocalDate(),
                        rs.getString("text")), sheetId, claimId);
    }

    /** Every claim's comment lines on the sheet written on or before the date (every one when null), by claim id. */
    public Map<Long, List<String>> linesBySheet(String sheetId, LocalDate upTo) {
        Map<Long, List<String>> out = new HashMap<>();
        jdbc.query("SELECT claim_id, by_user, on_date, text FROM claim_comment WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    LocalDate on = rs.getDate("on_date").toLocalDate();
                    if (upTo != null && on.isAfter(upTo)) return;
                    out.computeIfAbsent(rs.getLong("claim_id"), k -> new ArrayList<>())
                            .add(line(rs.getString("by_user"), on, rs.getString("text")));
                }, sheetId);
        return out;
    }

    private static String line(String user, LocalDate on, String text) {
        return user + " on " + on + ": " + text;
    }
}
