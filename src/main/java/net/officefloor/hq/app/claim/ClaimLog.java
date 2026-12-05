package net.officefloor.hq.app.claim;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Each claim's status log: one line per status it has had, oldest first, as
 * {@code <STATUS> by <user> on <date> due=<due>} — the date the sheet's today when the change was made and the
 * due the claim's due as computed at that moment (n/a when none).
 */
@Service
public class ClaimLog {
    private final JdbcTemplate jdbc;
    private final ClaimRepository claims;
    private final PersonRepository people;
    private final RateRepository rates;
    private final SettingsRepository settings;
    private final SheetRepository sheets;

    public ClaimLog(JdbcTemplate jdbc, ClaimRepository claims, PersonRepository people, RateRepository rates,
            SettingsRepository settings, SheetRepository sheets) {
        this.jdbc = jdbc;
        this.claims = claims;
        this.people = people;
        this.rates = rates;
        this.settings = settings;
        this.sheets = sheets;
    }

    /** Logs the status the claim (as it now is) has just taken, by the user. */
    public void record(Claim claim, String user) {
        LocalDate today = sheets.today(claim.sheetId());
        Long due = SettlingDue.of(claim, claims, people, rates, settings, sheets);
        jdbc.update("INSERT INTO claim_log (sheet_id, claim_id, status, by_user, on_date, due_cents)"
                + " VALUES (?, ?, ?, ?, ?, ?)", claim.sheetId(), claim.id(), claim.status().name(),
                user == null ? "" : user, Date.valueOf(today), due);
    }

    /** The date of the claim's latest log line in the status (null when it never had it). */
    public LocalDate lastOn(String sheetId, long claimId, ClaimStatus status) {
        List<Date> found = jdbc.queryForList("SELECT on_date FROM claim_log WHERE sheet_id = ? AND claim_id = ?"
                + " AND status = ? ORDER BY id DESC LIMIT 1", Date.class, sheetId, claimId, status.name());
        return found.isEmpty() ? null : found.get(0).toLocalDate();
    }

    /** The claim's log lines, oldest first. */
    public List<String> lines(String sheetId, long claimId) {
        return jdbc.query("SELECT status, by_user, on_date, due_cents FROM claim_log"
                + " WHERE sheet_id = ? AND claim_id = ? ORDER BY id",
                (rs, i) -> line(rs.getString("status"), rs.getString("by_user"),
                        rs.getDate("on_date").toLocalDate(), rs.getObject("due_cents", Long.class)),
                sheetId, claimId);
    }

    /** Every claim's log lines on the sheet, oldest first, by claim id. */
    public Map<Long, List<String>> linesBySheet(String sheetId) {
        Map<Long, List<String>> out = new HashMap<>();
        jdbc.query("SELECT claim_id, status, by_user, on_date, due_cents FROM claim_log"
                + " WHERE sheet_id = ? ORDER BY id", rs -> {
                    out.computeIfAbsent(rs.getLong("claim_id"), k -> new ArrayList<>())
                            .add(line(rs.getString("status"), rs.getString("by_user"),
                                    rs.getDate("on_date").toLocalDate(), rs.getObject("due_cents", Long.class)));
                }, sheetId);
        return out;
    }

    private static String line(String status, String user, LocalDate on, Long due) {
        return status + " by " + user + " on " + on + " due=" + (due == null ? "n/a" : Claim.money(due));
    }
}
