package net.officefloor.hq.app.opening;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the opening balances pasted onto each sheet: amounts added to a person's carried figure for a period. */
@Repository
public class OpeningRepository {

    /** A person's opening for a period, in cents (the sum of every amount added for them). */
    public record Opening(long personId, long periodId, long cents) {
    }

    private final JdbcTemplate jdbc;

    public OpeningRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Adds an amount (cents) to the person's opening for the period. */
    public void add(String sheetId, long personId, long periodId, long cents) {
        jdbc.update("INSERT INTO opening (sheet_id, person_id, period_id, amount_cents) VALUES (?, ?, ?, ?)",
                sheetId, personId, periodId, cents);
    }

    /** Adds an amount (cents) to the person's opening for the period, returning the id of the row added. */
    public long addReturningId(String sheetId, long personId, long periodId, long cents) {
        org.springframework.jdbc.support.GeneratedKeyHolder keys = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO opening (sheet_id, person_id, period_id, amount_cents) VALUES (?, ?, ?, ?)",
                    new String[] { "id" });
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setLong(3, periodId);
            ps.setLong(4, cents);
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    /** Every person's opening for every period on the sheet. */
    public List<Opening> list(String sheetId) {
        return jdbc.query("SELECT person_id, period_id, SUM(amount_cents) FROM opening WHERE sheet_id = ?"
                + " GROUP BY person_id, period_id ORDER BY period_id, person_id",
                (rs, i) -> new Opening(rs.getLong(1), rs.getLong(2), rs.getLong(3)), sheetId);
    }
}
