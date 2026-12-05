package net.officefloor.hq.app.claim;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** Stores the claims on each sheet. */
@Repository
public class ClaimRepository {

    private static final String COLUMNS = "id, sheet_id, person_id, amount_cents, claim_date, note, status, claim_number, settled_due_cents, opened_by, stated, stated_due_cents, corrects_number";

    private final JdbcTemplate jdbc;

    public ClaimRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Claim map(ResultSet rs, int i) throws SQLException {
        return new Claim(rs.getLong("id"), rs.getString("sheet_id"), rs.getLong("person_id"),
                rs.getLong("amount_cents"), rs.getDate("claim_date").toLocalDate(), rs.getString("note"),
                ClaimStatus.valueOf(rs.getString("status")), rs.getObject("claim_number", Long.class),
                rs.getObject("settled_due_cents", Long.class),
                rs.getString("opened_by"), rs.getBoolean("stated"), rs.getObject("stated_due_cents", Long.class),
                rs.getObject("corrects_number", Long.class));
    }

    /** The sheet's claims, newest first. */
    public List<Claim> list(String sheetId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? ORDER BY id DESC",
                ClaimRepository::map, sheetId);
    }

    /** The claim with this id on this sheet, or null. */
    public Claim find(String sheetId, long id) {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? AND id = ?",
                ClaimRepository::map, sheetId, id);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Adds a claim to a person on the sheet. */
    public Claim insert(String sheetId, long personId, long amountCents, LocalDate date, String note, Long corrects) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO claim (sheet_id, person_id, amount_cents, claim_date, note, corrects_number) VALUES (?, ?, ?, ?, ?, ?)",
                    new String[] {"id"});
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setLong(3, amountCents);
            ps.setDate(4, Date.valueOf(date));
            ps.setString(5, note);
            ps.setObject(6, corrects, java.sql.Types.BIGINT);
            return ps;
        }, keys);
        return new Claim(keys.getKey().longValue(), sheetId, personId, amountCents, date, note, ClaimStatus.DRAFT, null, null, null, false, null, corrects);
    }

    /** Changes a claim's amount, date, note and the number it corrects. */
    public void update(Claim c) {
        jdbc.update("UPDATE claim SET amount_cents = ?, claim_date = ?, note = ?, corrects_number = ? WHERE id = ?",
                c.amountCents(), Date.valueOf(c.date()), c.note(), c.corrects(), c.id());
    }

    /** Moves a claim from one status to another; false (and nothing changed) when it is no longer in the first. */
    public boolean changeStatus(long id, ClaimStatus from, ClaimStatus to) {
        return jdbc.update("UPDATE claim SET status = ? WHERE id = ? AND status = ?", to.name(), id, from.name()) == 1;
    }

    /**
     * Gives the claim the sheet's next number. The counter is bumped and read in one statement, and its
     * row stays locked until the transaction ends, so claims opened at the same moment get distinct
     * numbers with no gaps.
     */
    public long assignNextNumber(String sheetId, long id) {
        Long number = jdbc.queryForObject("SELECT last_claim_number FROM FINAL TABLE "
                + "(UPDATE sheet SET last_claim_number = last_claim_number + 1 WHERE id = ?)", Long.class, sheetId);
        jdbc.update("UPDATE claim SET claim_number = ? WHERE id = ?", number, id);
        return number;
    }

    /** Fixes the due a claim had when it was settled (null to keep it live). */
    public void setSettledDue(long id, Long dueCents) {
        jdbc.update("UPDATE claim SET settled_due_cents = ? WHERE id = ?", dueCents, id);
    }

    /** Records the user who opened a claim. */
    public void setOpenedBy(long id, String user) {
        jdbc.update("UPDATE claim SET opened_by = ? WHERE id = ?", user, id);
    }

    /** The claim on the sheet with this number, or null. */
    public Claim findByNumber(String sheetId, long number) {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? AND claim_number = ?",
                ClaimRepository::map, sheetId, number);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The person's claims on the sheet, newest first. */
    public List<Claim> listForPerson(String sheetId, long personId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY id DESC",
                ClaimRepository::map, sheetId, personId);
    }

    /** Binds a claim to the figure it has at a statement (null: none), or unbinds it (stated false). */
    public void setStated(long id, boolean stated, Long dueCents) {
        jdbc.update("UPDATE claim SET stated = ?, stated_due_cents = ? WHERE id = ?", stated, stated ? dueCents : null, id);
    }
}
