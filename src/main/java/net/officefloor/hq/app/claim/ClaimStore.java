package net.officefloor.hq.app.claim;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.util.List;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Persists the claims of each person on a sheet, listed newest first. */
@Repository
public class ClaimStore {

    private final JdbcTemplate jdbc;

    public ClaimStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String COLUMNS = "id, person_id, amount_cents, claim_date, note, status";

    private static final RowMapper<Claim> ROW = (rs, i) -> new Claim(rs.getLong("id"), rs.getLong("person_id"),
            Claim.money(rs.getLong("amount_cents")), rs.getDate("claim_date").toLocalDate().toString(),
            rs.getString("note"), rs.getString("status"));

    public List<Claim> list(String sheetId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? ORDER BY id DESC", ROW, sheetId);
    }

    /** The claim on the sheet; null when no such claim is on it. */
    public Claim find(String sheetId, long id) {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ?", ROW,
                id, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Move a claim from status {@code from} to {@code to}; false when it is no longer at {@code from}. */
    public boolean changeStatus(String sheetId, long id, String from, String to) {
        return jdbc.update("UPDATE claim SET status = ? WHERE id = ? AND sheet_id = ? AND status = ?",
                to, id, sheetId, from) == 1;
    }

    /** True when the person is on the sheet. */
    public boolean personOnSheet(String sheetId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE sheet_id = ? AND id = ?",
                Integer.class, sheetId, personId);
        return n != null && n > 0;
    }

    /** The name of a person on the sheet. */
    public String personName(String sheetId, long personId) {
        return jdbc.queryForObject("SELECT name FROM person WHERE sheet_id = ? AND id = ?",
                String.class, sheetId, personId);
    }

    public Claim add(String sheetId, long personId, ClaimInput in) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO claim (sheet_id, person_id, amount_cents, claim_date, note, created_by)"
                            + " VALUES (?, ?, ?, ?, ?, ?)",
                    new String[] {"ID"});
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setLong(3, in.cents());
            ps.setDate(4, Date.valueOf(in.date()));
            ps.setString(5, in.note());
            ps.setString(6, in.user());
            return ps;
        }, keys);
        long id = Objects.requireNonNull(keys.getKey()).longValue();
        return new Claim(id, personId, Claim.money(in.cents()), in.date().toString(), in.note(), "DRAFT");
    }

    /** Update a claim on the sheet; null when no such claim is on it. */
    public Claim update(String sheetId, long id, ClaimInput in) {
        Claim was = find(sheetId, id);
        if (was == null) return null;
        jdbc.update("UPDATE claim SET amount_cents = ?, claim_date = ?, note = ? WHERE id = ? AND sheet_id = ?",
                in.cents(), Date.valueOf(in.date()), in.note(), id, sheetId);
        return new Claim(id, was.personId(), Claim.money(in.cents()), in.date().toString(), in.note(), was.status());
    }
}
