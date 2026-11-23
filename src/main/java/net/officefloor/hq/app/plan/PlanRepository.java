package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for the sheet's plans and the plan dates they have made claims for. */
@Repository
public class PlanRepository {

    private final JdbcTemplate jdbc;

    public PlanRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's plans, in the order added, each with how many claims it has made. */
    public List<Plan> list(String sheetId) {
        java.util.Map<Long, List<PlanPause>> pauses = new java.util.HashMap<>();
        jdbc.query("SELECT z.plan_id, z.paused_on, z.resumed_on FROM plan_pause z JOIN plan p ON p.id = z.plan_id"
                + " WHERE p.sheet_id = ? ORDER BY z.id",
                rs -> {
                    pauses.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>())
                            .add(new PlanPause(rs.getObject(2, LocalDate.class), rs.getObject(3, LocalDate.class)));
                },
                sheetId);
        java.util.Map<Long, List<PlanAmendment>> changes = new java.util.HashMap<>();
        jdbc.query("SELECT c.plan_id, c.changed_on, c.amount FROM plan_change c JOIN plan p ON p.id = c.plan_id"
                + " WHERE p.sheet_id = ? ORDER BY c.id",
                rs -> {
                    changes.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>())
                            .add(new PlanAmendment(rs.getObject(2, LocalDate.class), rs.getBigDecimal(3)));
                },
                sheetId);
        return jdbc.query("SELECT p.id, p.sheet_id, p.person_id, p.amount, p.start_date, p.every_days, p.day_of_month, p.end_date, p.target_sheet_id,"
                + " (SELECT COUNT(*) FROM plan_claim c WHERE c.plan_id = p.id) AS generated"
                + " FROM plan p WHERE p.sheet_id = ? ORDER BY p.id",
                (rs, n) -> new Plan(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getBigDecimal(4),
                        rs.getObject(5, LocalDate.class), rs.getObject(6, Integer.class), rs.getObject(7, Integer.class),
                        rs.getObject(8, LocalDate.class), rs.getInt(10), List.copyOf(pauses.getOrDefault(rs.getLong(1), List.of())),
                        List.copyOf(changes.getOrDefault(rs.getLong(1), List.of())), rs.getString(9)),
                sheetId);
    }

    /** The sheet's plan with the id, if any. */
    public java.util.Optional<Plan> find(String sheetId, long planId) {
        return list(sheetId).stream().filter(p -> p.id() == planId).findFirst();
    }

    /** Pause the plan from the day. */
    public void pause(long planId, LocalDate day) {
        jdbc.update("INSERT INTO plan_pause (plan_id, paused_on) VALUES (?, ?)", planId, day);
    }

    /** Resume the plan's open pause from the day (a day before the pause leaves the pause skipping nothing). */
    public void resume(long planId, LocalDate day) {
        jdbc.update("UPDATE plan_pause SET resumed_on = CASE WHEN ? < paused_on THEN paused_on ELSE ? END"
                + " WHERE plan_id = ? AND resumed_on IS NULL", day, day, planId);
    }

    /** Change the plan's amount from the day, and keep the change in its history. */
    public void changeAmount(long planId, LocalDate day, BigDecimal amount) {
        jdbc.update("UPDATE plan SET amount = ? WHERE id = ?", amount, planId);
        jdbc.update("INSERT INTO plan_change (plan_id, changed_on, amount) VALUES (?, ?, ?)", planId, day, amount);
    }

    /** Add a plan, after the sheet's others. */
    public void add(String sheetId, long personId, BigDecimal amount, LocalDate start, Integer every, Integer day,
            LocalDate end, String targetSheet) {
        jdbc.update("INSERT INTO plan (sheet_id, person_id, amount, start_date, every_days, day_of_month, end_date, target_sheet_id)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?)", sheetId, personId, amount, start, every, day, end, targetSheet);
    }

    /** Whether the plan has made its claim for the date. */
    public boolean made(long planId, LocalDate date) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM plan_claim WHERE plan_id = ? AND plan_date = ?", Integer.class,
                planId, date);
        return n != null && n > 0;
    }

    /** Record the claim the plan made for the date; false when one was already recorded. */
    public boolean record(String sheetId, long planId, LocalDate date, long claimId) {
        try {
            jdbc.update("INSERT INTO plan_claim (plan_id, plan_date, sheet_id, claim_id) VALUES (?, ?, ?, ?)", planId, date,
                    sheetId, claimId);
            return true;
        } catch (DuplicateKeyException taken) {
            return false;
        }
    }

    /** The ids of the claims the plan has made, by plan date. */
    public List<Long> claimIds(long planId) {
        return jdbc.queryForList("SELECT claim_id FROM plan_claim WHERE plan_id = ? ORDER BY plan_date", Long.class, planId);
    }
}
