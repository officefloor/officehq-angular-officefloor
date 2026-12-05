package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Each claim's lines, in the order added, shown as {@code <label> <qty> x <unit>}. */
@Service
public class ClaimLines {
    private final JdbcTemplate jdbc;

    public ClaimLines(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Keeps a line on the claim; the claim's amount from its lines (in cents) is returned. */
    public long add(long claimId, String label, int qty, long unitCents) {
        jdbc.update("INSERT INTO claim_line (claim_id, label, qty, unit_cents) VALUES (?, ?, ?, ?)",
                claimId, label, qty, unitCents);
        Long total = jdbc.queryForObject("SELECT COALESCE(SUM(qty * unit_cents), 0) FROM claim_line WHERE claim_id = ?",
                Long.class, claimId);
        return total == null ? 0 : total;
    }

    /** Whether the claim has any lines. */
    public boolean has(long claimId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim_line WHERE claim_id = ?", Integer.class, claimId);
        return n != null && n > 0;
    }

    /** The claim's lines, in the order added. */
    public List<String> lines(long claimId) {
        return jdbc.query("SELECT label, qty, unit_cents FROM claim_line WHERE claim_id = ? ORDER BY id",
                (rs, i) -> line(rs.getString("label"), rs.getInt("qty"), rs.getLong("unit_cents")), claimId);
    }

    /** Every claim's lines on the sheet, by claim id. */
    public Map<Long, List<String>> linesBySheet(String sheetId) {
        Map<Long, List<String>> out = new HashMap<>();
        jdbc.query("SELECT l.claim_id, l.label, l.qty, l.unit_cents FROM claim_line l JOIN claim c ON c.id = l.claim_id"
                + " WHERE c.sheet_id = ? ORDER BY l.id",
                rs -> {
                    out.computeIfAbsent(rs.getLong("claim_id"), k -> new ArrayList<>())
                            .add(line(rs.getString("label"), rs.getInt("qty"), rs.getLong("unit_cents")));
                }, sheetId);
        return out;
    }

    static String line(String label, int qty, long unitCents) {
        return label + " " + qty + " x " + Claim.money(unitCents);
    }
}
