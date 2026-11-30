package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** Stores the claims of the people on each sheet. */
@Repository
public class ClaimRepository {

    private static final RowMapper<ClaimResponse> ROW = (rs, n) -> new ClaimResponse(rs.getLong("id"),
            rs.getLong("person_id"), rs.getBigDecimal("amount").setScale(2).toPlainString(),
            rs.getDate("claim_date").toLocalDate().toString(), rs.getString("note"));

    private final JdbcTemplate jdbc;

    public ClaimRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Every claim on the sheet, newest first. */
    public List<ClaimResponse> list(String sheetId) {
        return jdbc.query("SELECT id, person_id, amount, claim_date, note FROM claim WHERE sheet_id = ? "
                + "ORDER BY id DESC", ROW, sheetId);
    }

    public ClaimResponse add(String sheetId, long personId, BigDecimal amount, LocalDate date, String note) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO claim (sheet_id, person_id, amount, claim_date, note) VALUES (?, ?, ?, ?, ?)",
                    new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setBigDecimal(3, amount);
            ps.setDate(4, Date.valueOf(date));
            ps.setString(5, note);
            return ps;
        }, keys);
        return new ClaimResponse(keys.getKey().longValue(), personId, amount.setScale(2).toPlainString(),
                date.toString(), note);
    }

    /** Change a claim's amount, date and note; empty when the sheet has no such claim. */
    public Optional<ClaimResponse> update(String sheetId, long id, BigDecimal amount, LocalDate date, String note) {
        int n = jdbc.update("UPDATE claim SET amount = ?, claim_date = ?, note = ? WHERE sheet_id = ? AND id = ?",
                amount, Date.valueOf(date), note, sheetId, id);
        if (n == 0) {
            return Optional.empty();
        }
        return jdbc.query("SELECT id, person_id, amount, claim_date, note FROM claim WHERE id = ?", ROW, id)
                .stream().findFirst();
    }
}
