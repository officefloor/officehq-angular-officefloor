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
                "SELECT id, person_id, amount, claim_date, note FROM claim WHERE sheet_id = ? ORDER BY id DESC",
                (rs, i) -> new Claim(rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3).setScale(2).toPlainString(),
                        rs.getDate(4).toLocalDate().toString(), rs.getString(5)),
                sheetId);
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
        return claim(keys.getKey().longValue(), personId, fields);
    }

    /** Change a claim on the sheet; null when the sheet has no such claim. */
    public Claim update(String sheetId, long id, ClaimFields fields) {
        List<Long> owner = jdbc.query("SELECT person_id FROM claim WHERE id = ? AND sheet_id = ?",
                (rs, i) -> rs.getLong(1), id, sheetId);
        if (owner.isEmpty()) {
            return null;
        }
        jdbc.update("UPDATE claim SET amount = ?, claim_date = ?, note = ? WHERE id = ? AND sheet_id = ?",
                fields.amount(), Date.valueOf(fields.date()), fields.note(), id, sheetId);
        return claim(id, owner.get(0), fields);
    }

    /** The name of a person on the sheet (as it is now). */
    public String personName(String sheetId, long personId) {
        return jdbc.queryForObject("SELECT name FROM person WHERE id = ? AND sheet_id = ?", String.class,
                personId, sheetId);
    }

    private static Claim claim(long id, long personId, ClaimFields fields) {
        return new Claim(id, personId, fields.amount().setScale(2).toPlainString(), fields.date().toString(),
                fields.note());
    }

    /** Remove every claim (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM claim");
    }
}
