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

    private static final String COLUMNS = "id, person_id, amount_cents, claim_date, note, status, number, due_cents, opened_by, stated, stated_cents, corrects_number";

    private static final RowMapper<Claim> ROW = (rs, i) -> new Claim(rs.getLong("id"), rs.getLong("person_id"),
            Claim.money(rs.getLong("amount_cents")), rs.getDate("claim_date").toLocalDate().toString(),
            rs.getString("note"), rs.getString("status"), rs.getObject("number", Long.class), due(rs.getObject("due_cents", Long.class)),
            rs.getString("opened_by"), rs.getBoolean("stated"), due(rs.getObject("stated_cents", Long.class)),
            rs.getObject("corrects_number", Long.class));

    private static String due(Long cents) {
        return cents == null ? null : Claim.money(cents);
    }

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

    /** Open a DRAFT claim, recording who opened it; false when it is no longer a draft. */
    public boolean open(String sheetId, long id, String user) {
        return jdbc.update("UPDATE claim SET status = 'OPEN', opened_by = ? WHERE id = ? AND sheet_id = ? AND status = 'DRAFT'",
                user, id, sheetId) == 1;
    }

    /**
     * Settle an OPEN claim, fixing its due in the same update: its amount times its person's grade (the one in force on its date)
     * rate in force on the claim's date (the latest from-date on or before it) / 100, in cents rounded
     * half to even and at least the sheet's floor (a correction: no floor, its size rounded the same way;
     * NULL when no rate applies); a claim bound by a statement freezes its bound figure. False when it is no
     * longer OPEN, or when {@code user} is the one who opened it. The late charge {@code lateCents}
     * is frozen in on top of the figure.
     */
    public boolean settle(String sheetId, long id, String user, long lateCents) {
        return jdbc.update("UPDATE claim c SET status = 'SETTLED', due_cents = (" + SETTLE_DUE + ") + ?"
                + " WHERE c.id = ? AND c.sheet_id = ? AND c.status = 'OPEN'"
                + " AND (c.opened_by IS NULL OR c.opened_by <> ?)", lateCents, id, sheetId, user) == 1;
    }

    /** The claim's figure, in cents, that settling it now would fix before its late charge; null when
     *  no figure applies (n/a). */
    public Long settleDue(String sheetId, long id) {
        List<Long> found = jdbc.query("SELECT " + SETTLE_DUE + " AS due FROM claim c WHERE c.id = ? AND c.sheet_id = ?",
                (rs, i) -> rs.getObject("due", Long.class), id, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The due a settle fixes, over the claim aliased {@code c}. */
    private static final String SETTLE_DUE = "CASE WHEN c.stated THEN c.stated_cents ELSE ("
                + "SELECT CASE WHEN c.amount_cents < 0 THEN -(" + rounded("-c.amount_cents") + ")"
                + " ELSE GREATEST(s.floor_cents, " + rounded("c.amount_cents") + ") END FROM person p"
                + " JOIN rate r ON r.sheet_id = p.sheet_id AND r.grade = (SELECT g.grade FROM person_grade g"
                + " WHERE g.person_id = p.id AND (g.from_date IS NULL OR g.from_date <= c.claim_date)"
                + " ORDER BY g.from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY)"
                + " JOIN sheet s ON s.id = p.sheet_id"
                + " WHERE p.id = c.person_id AND p.sheet_id = c.sheet_id"
                + " AND (r.from_date IS NULL OR r.from_date <= c.claim_date)"
                + " ORDER BY r.from_date DESC NULLS LAST FETCH FIRST 1 ROW ONLY) END";

    /** {@code amount} (0 or more cents) times the rate r.rate_bp / 10000, rounded half to even.
     *  A correction rounds its size the same way and keeps its sign, with no floor. */
    private static String rounded(String amount) {
        String n = "(" + amount + ") * r.rate_bp";
        return "CASE WHEN MOD(" + n + ", 10000) > 5000"
                + " OR (MOD(" + n + ", 10000) = 5000 AND MOD(" + n + " / 10000, 2) = 1)"
                + " THEN " + n + " / 10000 + 1 ELSE " + n + " / 10000 END";
    }

    /**
     * Give an opened claim the sheet's next number and return it. The sheet's counter row is
     * updated first, so concurrent openings on one sheet queue on its lock and each gets its own.
     */
    public synchronized long number(String sheetId, long id) {
        jdbc.update("UPDATE sheet SET claims_numbered = claims_numbered + 1 WHERE id = ?", sheetId);
        Long n = jdbc.queryForObject("SELECT claims_numbered FROM sheet WHERE id = ?", Long.class, sheetId);
        long number = Objects.requireNonNull(n);
        jdbc.update("UPDATE claim SET number = ? WHERE id = ? AND sheet_id = ?", number, id, sheetId);
        return number;
    }

    /** The person's claims, newest first. */
    public List<Claim> listOf(String sheetId, long personId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM claim WHERE sheet_id = ? AND person_id = ? ORDER BY id DESC",
                ROW, sheetId, personId);
    }

    /** Bind a claim to a figure (null: no rate applied), or unbind it when {@code stated} is false. */
    public void bind(String sheetId, long id, boolean stated, Long cents) {
        jdbc.update("UPDATE claim SET stated = ?, stated_cents = ? WHERE id = ? AND sheet_id = ?",
                stated, stated ? cents : null, id, sheetId);
    }

    /** True when the person has a SETTLED claim numbered {@code number} on the sheet. */
    public boolean settledOf(String sheetId, long personId, long number) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND number = ? AND status = 'SETTLED'", Integer.class, sheetId, personId, number);
        return n != null && n > 0;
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
                    "INSERT INTO claim (sheet_id, person_id, amount_cents, claim_date, note, created_by, corrects_number)"
                            + " VALUES (?, ?, ?, ?, ?, ?, ?)",
                    new String[] {"ID"});
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setLong(3, in.cents());
            ps.setDate(4, Date.valueOf(in.date()));
            ps.setString(5, in.note());
            ps.setString(6, in.user());
            ps.setObject(7, in.corrects());
            return ps;
        }, keys);
        long id = Objects.requireNonNull(keys.getKey()).longValue();
        return new Claim(id, personId, Claim.money(in.cents()), in.date().toString(), in.note(), "DRAFT", null, null, null, false, null, in.corrects());
    }

    /** Update a DRAFT claim on the sheet; null when no such draft is on it. */
    public Claim update(String sheetId, long id, ClaimInput in) {
        int n = jdbc.update("UPDATE claim SET amount_cents = ?, claim_date = ?, note = ?, corrects_number = ? WHERE id = ? AND sheet_id = ?"
                + " AND status = 'DRAFT'", in.cents(), Date.valueOf(in.date()), in.note(), in.corrects(), id, sheetId);
        return n == 1 ? find(sheetId, id) : null;
    }
}
