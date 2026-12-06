package net.officefloor.hq.app.plan;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** Stores each sheet's plans, in the order they were added, and the dates each has made a claim for. */
@Repository
public class PlanRepository {

    private static final String SELECT = "SELECT p.id, p.sheet_id, p.person_id, p.amount_cents, p.start_date,"
            + " p.every_days, p.end_date, (SELECT COUNT(*) FROM plan_claim c WHERE c.plan_id = p.id), p.month_day, p.target_sheet_id FROM plan p";

    private final JdbcTemplate jdbc;

    public PlanRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private List<Plan> query(String where, Object... args) {
        List<Plan> found = jdbc.query(SELECT + " " + where, (rs, i) -> new Plan(rs.getLong(1), rs.getString(2), rs.getLong(3),
                rs.getLong(4), rs.getDate(5).toLocalDate(), rs.getInt(6), rs.getDate(7).toLocalDate(), rs.getInt(8), rs.getInt(9),
                List.of(), List.of(), rs.getString(10)), args);
        return found.stream().map(p -> new Plan(p.id(), p.sheetId(), p.personId(), p.amountCents(), p.start(), p.every(),
                p.end(), p.generated(), p.day(), pauses(p.id()), changes(p.id()), p.targetSheetId())).toList();
    }

    /** The plan's pauses, in the order they were made. */
    private List<PlanPause> pauses(long planId) {
        return jdbc.query("SELECT paused_on, resumed_on FROM plan_pause WHERE plan_id = ? ORDER BY id",
                (rs, i) -> new PlanPause(rs.getDate(1).toLocalDate(),
                        rs.getDate(2) == null ? null : rs.getDate(2).toLocalDate()), planId);
    }

    /** The plan's amount changes, oldest first. */
    private List<PlanChange> changes(long planId) {
        return jdbc.query("SELECT changed_on, amount_cents FROM plan_change WHERE plan_id = ? ORDER BY id",
                (rs, i) -> new PlanChange(rs.getDate(1).toLocalDate(), rs.getLong(2)), planId);
    }

    /** Changes the plan's amount on the day given: claims generated from then on take it. */
    public void changeAmount(long planId, LocalDate on, long amountCents) {
        jdbc.update("UPDATE plan SET amount_cents = ? WHERE id = ?", amountCents, planId);
        jdbc.update("INSERT INTO plan_change (plan_id, changed_on, amount_cents) VALUES (?, ?, ?)", planId,
                Date.valueOf(on), amountCents);
    }

    /** Pauses the plan from the day given. */
    public void pause(long planId, LocalDate on) {
        jdbc.update("INSERT INTO plan_pause (plan_id, paused_on) VALUES (?, ?)", planId, Date.valueOf(on));
    }

    /** Resumes the plan's open pause on the day given. */
    public void resume(long planId, LocalDate on) {
        jdbc.update("UPDATE plan_pause SET resumed_on = ? WHERE plan_id = ? AND resumed_on IS NULL", Date.valueOf(on),
                planId);
    }

    /** The sheet's plans, in the order they were added. */
    public List<Plan> list(String sheetId) {
        return query("WHERE p.sheet_id = ? ORDER BY p.id", sheetId);
    }

    /** The plan by id, or null. */
    public Plan find(long id) {
        List<Plan> found = query("WHERE p.id = ?", id);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Adds a plan to a person on the sheet. */
    public Plan insert(String sheetId, long personId, ValidPlan plan) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("INSERT INTO plan (sheet_id, person_id, amount_cents,"
                    + " start_date, every_days, end_date, month_day, target_sheet_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", new String[] {"id"});
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setLong(3, plan.amountCents());
            ps.setDate(4, Date.valueOf(plan.start()));
            if (plan.day() > 0) {
                ps.setNull(5, java.sql.Types.INTEGER);
            } else {
                ps.setInt(5, plan.every());
            }
            ps.setDate(6, Date.valueOf(plan.end()));
            if (plan.day() > 0) {
                ps.setInt(7, plan.day());
            } else {
                ps.setNull(7, java.sql.Types.INTEGER);
            }
            ps.setString(8, plan.sheet());
            return ps;
        }, keys);
        return find(keys.getKey().longValue());
    }

    /** Locks the sheet so two generations never make the same plan date twice. */
    public void lockSheet(String sheetId) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", sheetId);
    }

    /** The dates the plan has already made a claim for. */
    public java.util.Set<LocalDate> madeDates(long planId) {
        return new java.util.HashSet<>(jdbc.query("SELECT claim_date FROM plan_claim WHERE plan_id = ?",
                (rs, i) -> rs.getDate(1).toLocalDate(), planId));
    }

    /** The ids of the claims the plan has made, by date. */
    public List<Long> madeClaimIds(long planId) {
        return jdbc.query("SELECT claim_id FROM plan_claim WHERE plan_id = ? ORDER BY claim_date",
                (rs, i) -> rs.getLong(1), planId);
    }

    /** Records that the plan made the claim for the date. */
    public void made(long planId, LocalDate date, long claimId) {
        jdbc.update("INSERT INTO plan_claim (plan_id, claim_date, claim_id) VALUES (?, ?, ?)", planId,
                Date.valueOf(date), claimId);
    }
}
