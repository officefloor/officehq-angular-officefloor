package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** Stores each sheet's plans and the dates each plan has made its claim for. */
@Repository
public class PlanRepository {
    private static final String SELECT = "SELECT p.id, p.person_id, p.amount, p.start_date, p.every_days, p.day_of_month, p.end_date, p.target_sheet, "
            + "(SELECT COUNT(*) FROM plan_claim c WHERE c.plan_id = p.id) AS generated, "
            + "(SELECT s.today FROM sheet s WHERE s.id = p.sheet_id) AS sheet_today FROM plan p ";

    private final JdbcTemplate jdbc;

    public PlanRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private PlanResponse row(java.sql.ResultSet rs) throws java.sql.SQLException {
        PlanResponse plan = new PlanResponse(rs.getLong("id"), rs.getLong("person_id"),
                rs.getBigDecimal("amount").setScale(2).toPlainString(),
                rs.getDate("start_date").toLocalDate().toString(), (Integer) rs.getObject("every_days", Integer.class),
                (Integer) rs.getObject("day_of_month", Integer.class),
                rs.getDate("end_date").toLocalDate().toString(), rs.getInt("generated"), List.of(), false, List.of(),
                rs.getString("target_sheet"));
        List<PlanPause> pauses = pauses(plan.id());
        plan = plan.withPaused(pauses.stream().anyMatch(p -> p.resumedOn() == null)).withChanges(changes(plan.id()));
        Date today = rs.getDate("sheet_today");
        return today == null ? plan
                : plan.withNextDates(GeneratePlanClaims.nextDates(plan, pauses, today.toLocalDate(), 5));
    }

    /** The sheet's plans, in the order they were added. */
    public List<PlanResponse> list(String sheetId) {
        return jdbc.query(SELECT + "WHERE p.sheet_id = ? ORDER BY p.id", (rs, n) -> row(rs), sheetId);
    }

    public PlanResponse add(String sheetId, long personId, BigDecimal amount, LocalDate start, Integer every, Integer day,
            LocalDate end, String targetSheet) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO plan (sheet_id, person_id, amount, start_date, every_days, day_of_month, end_date, target_sheet) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setBigDecimal(3, amount);
            ps.setDate(4, Date.valueOf(start));
            ps.setObject(5, every, java.sql.Types.INTEGER);
            ps.setObject(6, day, java.sql.Types.INTEGER);
            ps.setDate(7, Date.valueOf(end));
            ps.setString(8, targetSheet);
            return ps;
        }, keys);
        long id = keys.getKey().longValue();
        return jdbc.query(SELECT + "WHERE p.id = ?", (rs, n) -> row(rs), id).get(0);
    }

    /** The plan on the sheet, if there is one. */
    public java.util.Optional<PlanResponse> find(String sheetId, long planId) {
        return jdbc.query(SELECT + "WHERE p.sheet_id = ? AND p.id = ?", (rs, n) -> row(rs), sheetId, planId).stream()
                .findFirst();
    }

    /** The plan's pauses, in the order made. */
    public List<PlanPause> pauses(long planId) {
        return jdbc.query("SELECT paused_on, resumed_on FROM plan_pause WHERE plan_id = ? ORDER BY id",
                (rs, n) -> new PlanPause(rs.getDate("paused_on").toLocalDate(),
                        rs.getDate("resumed_on") == null ? null : rs.getDate("resumed_on").toLocalDate()),
                planId);
    }

    /** The plan's amount changes, oldest first. */
    public List<PlanChange> changes(long planId) {
        return jdbc.query("SELECT changed_on, amount FROM plan_change WHERE plan_id = ? ORDER BY id",
                (rs, n) -> new PlanChange(rs.getDate("changed_on").toLocalDate().toString(),
                        rs.getBigDecimal("amount").setScale(2).toPlainString()),
                planId);
    }

    /** Change the plan's amount as of the day given; the claims generated from then on take it. */
    public void changeAmount(String sheetId, long planId, BigDecimal amount, LocalDate on) {
        jdbc.update("UPDATE plan SET amount = ? WHERE sheet_id = ? AND id = ?", amount, sheetId, planId);
        jdbc.update("INSERT INTO plan_change (sheet_id, plan_id, changed_on, amount) VALUES (?, ?, ?, ?)", sheetId,
                planId, Date.valueOf(on), amount);
    }

    public void pause(String sheetId, long planId, LocalDate on) {
        jdbc.update("INSERT INTO plan_pause (sheet_id, plan_id, paused_on) VALUES (?, ?, ?)", sheetId, planId,
                Date.valueOf(on));
    }

    public void resume(long planId, LocalDate on) {
        jdbc.update("UPDATE plan_pause SET resumed_on = ? WHERE plan_id = ? AND resumed_on IS NULL", Date.valueOf(on),
                planId);
    }

    /** The plan dates the plan has made its claim for. */
    public Set<LocalDate> datesMade(long planId) {
        Set<LocalDate> out = new HashSet<>();
        jdbc.query("SELECT claim_date FROM plan_claim WHERE plan_id = ?",
                rs -> {
                    out.add(rs.getDate("claim_date").toLocalDate());
                }, planId);
        return out;
    }

    /** The ids of the claims the plan has made, oldest first. */
    public List<Long> claimsMade(long planId) {
        return jdbc.query("SELECT claim_id FROM plan_claim WHERE plan_id = ? AND claim_id IS NOT NULL ORDER BY claim_id",
                (rs, n) -> rs.getLong("claim_id"), planId);
    }

    public void recordMade(long planId, LocalDate date, long claimId) {
        jdbc.update("INSERT INTO plan_claim (plan_id, claim_date, claim_id) VALUES (?, ?, ?)", planId, Date.valueOf(date),
                claimId);
    }

    /** A person merged into another: their plans become the other's. */
    public void movePerson(String sheetId, long fromId, long intoId) {
        jdbc.update("UPDATE plan SET person_id = ? WHERE sheet_id = ? AND person_id = ?", intoId, sheetId, fromId);
    }
}
