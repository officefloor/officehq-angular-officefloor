package net.officefloor.hq.app.claim;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;

/** The stored claims, kept per sheet, each belonging to a person on that sheet; listed newest first. */
@Service
public class ClaimStore {

    static final String NO_PERSON = "No such person on this sheet.";
    static final String NO_CLAIM = "No such claim on this sheet.";

    private final JdbcTemplate jdbc;

    public ClaimStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Claim> list(String sheetId) {
        return jdbc.query(
                "SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? ORDER BY id DESC", ClaimStore::row, sheetId);
    }

    private static final String COLUMNS = "id, person_id, amount, claim_date, note, status";

    private static Claim row(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return new Claim(rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3).setScale(2).toPlainString(),
                rs.getDate(4).toLocalDate().toString(), rs.getString(5), rs.getString(6));
    }

    /**
     * Move a claim on the sheet to the transition's status; refused (nothing written) when there is no
     * such claim or its status does not allow the change.
     */
    public Claim changeStatus(String sheetId, long id, ClaimStatus.Transition transition)
            throws InvalidSheetRequestException {
        List<Claim> found = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ? FOR UPDATE",
                ClaimStore::row, id, sheetId);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(NO_CLAIM);
        }
        Claim claim = found.get(0);
        if (!transition.from().contains(claim.status())) {
            throw new InvalidSheetRequestException(transition.refusal());
        }
        int n = jdbc.update("UPDATE claim SET status = ? WHERE id = ? AND sheet_id = ? AND status = ?",
                transition.to(), id, sheetId, claim.status());
        if (n != 1) {
            throw new InvalidSheetRequestException(transition.refusal());
        }
        return new Claim(claim.id(), claim.personId(), claim.amount(), claim.date(), claim.note(), transition.to());
    }

    public Claim add(String sheetId, long personId, ClaimFields fields) throws InvalidSheetRequestException {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM person WHERE id = ? AND sheet_id = ?",
                Integer.class, personId, sheetId);
        if (n == null || n == 0) {
            throw new InvalidSheetRequestException(NO_PERSON);
        }
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO claim (sheet_id, person_id, amount, claim_date, note) VALUES (?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setBigDecimal(3, fields.amount());
            ps.setDate(4, Date.valueOf(fields.date()));
            ps.setString(5, fields.note());
            return ps;
        }, keys);
        return claim(keys.getKey().longValue(), personId, fields, ClaimStatus.DRAFT);
    }

    /** Change a claim on the sheet; null when the sheet has no such claim. */
    public Claim update(String sheetId, long id, ClaimFields fields) {
        List<Claim> owner = jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE id = ? AND sheet_id = ?",
                ClaimStore::row, id, sheetId);
        if (owner.isEmpty()) {
            return null;
        }
        jdbc.update("UPDATE claim SET amount = ?, claim_date = ?, note = ? WHERE id = ? AND sheet_id = ?",
                fields.amount(), Date.valueOf(fields.date()), fields.note(), id, sheetId);
        return claim(id, owner.get(0).personId(), fields, owner.get(0).status());
    }

    /** The name of a person on the sheet (as it is now). */
    public String personName(String sheetId, long personId) {
        return jdbc.queryForObject("SELECT name FROM person WHERE id = ? AND sheet_id = ?", String.class,
                personId, sheetId);
    }

    private static Claim claim(long id, long personId, ClaimFields fields, String status) {
        return new Claim(id, personId, fields.amount().setScale(2).toPlainString(), fields.date().toString(),
                fields.note(), status);
    }

    /** Remove every claim (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM claim");
    }
}
