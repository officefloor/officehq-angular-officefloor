package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's plans and the claims they have made. */
@Repository
public class PlanRepository {

    private final JdbcTemplate jdbc;

    public PlanRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's plans in the order added, each with how many claims it has made and its next dates. */
    public List<PlanResponse> list(String sheetId) {
        List<LocalDate> todays = jdbc.query("SELECT today FROM sheet WHERE id = ?", (rs, n) -> rs.getDate(1).toLocalDate(),
                sheetId);
        LocalDate today = net.officefloor.hq.app.preview.Preview.apply(todays.isEmpty() ? null : todays.get(0));
        return jdbc.query("SELECT p.id, p.person_id, p.amount, p.start_date, p.every_days, p.end_date, p.day_of_month,"
                + " (SELECT COUNT(*) FROM plan_claim c WHERE c.plan_id = p.id), p.target_sheet"
                + " FROM plan p WHERE p.sheet_id = ? ORDER BY p.id",
                (rs, n) -> withNextDates(new PlanResponse(rs.getLong(1), rs.getLong(2),
                        rs.getBigDecimal(3).setScale(2).toPlainString(), rs.getDate(4).toLocalDate().toString(),
                        rs.getInt(5), (Integer) rs.getObject(7, Integer.class), rs.getDate(6).toLocalDate().toString(),
                        rs.getInt(8), "", false, List.of(), rs.getString(9)), today),
                sheetId);
    }

    /** How many next dates a plan shows. */
    private static final int NEXT_DATES = 5;

    /** The plan with its next dates: the first five plan dates after today and on or before the end. */
    private PlanResponse withNextDates(PlanResponse plan, LocalDate today) {
        List<Pause> pauses = pauses(plan.id());
        boolean paused = pauses.stream().anyMatch(p -> p.resumed() == null);
        String next = today == null || paused ? "" : GeneratePlans.planDates(plan, LocalDate.parse(plan.end())).stream()
                .filter(on -> on.isAfter(today) && !skipped(pauses, on)).limit(NEXT_DATES).map(LocalDate::toString)
                .collect(java.util.stream.Collectors.joining(", "));
        return new PlanResponse(plan.id(), plan.personId(), plan.amount(), plan.start(), plan.every(), plan.day(),
                plan.end(), plan.generated(), next, paused, changes(plan.id()), plan.sheet());
    }

    /** A pause of a plan: from the day paused to the day resumed (null while still paused). */
    public record Pause(LocalDate paused, LocalDate resumed) {
    }

    /** The plan's pauses in the order made. */
    public List<Pause> pauses(long planId) {
        return jdbc.query("SELECT paused_on, resumed_on FROM plan_pause WHERE plan_id = ? ORDER BY id",
                (rs, n) -> new Pause(rs.getDate(1).toLocalDate(),
                        rs.getDate(2) == null ? null : rs.getDate(2).toLocalDate()),
                planId);
    }

    /** Whether a plan date falls on or after a pause's day and before its resume day, so is skipped. */
    public static boolean skipped(List<Pause> pauses, LocalDate on) {
        for (Pause p : pauses)
            if (!on.isBefore(p.paused()) && (p.resumed() == null || on.isBefore(p.resumed()))) return true;
        return false;
    }

    /** The plan's amount changes, oldest first, each as "<date> amount=<amount>". */
    public List<String> changes(long planId) {
        return jdbc.query("SELECT changed_on, amount FROM plan_change WHERE plan_id = ? ORDER BY id",
                (rs, n) -> rs.getDate(1).toLocalDate() + " amount=" + rs.getBigDecimal(2).setScale(2).toPlainString(),
                planId);
    }

    /** Set the plan's amount for claims generated from now on, and record the change on the day. */
    public void changeAmount(String sheetId, long planId, LocalDate on, BigDecimal amount) {
        jdbc.update("UPDATE plan SET amount = ? WHERE id = ? AND sheet_id = ?", amount, planId, sheetId);
        jdbc.update("INSERT INTO plan_change (sheet_id, plan_id, changed_on, amount) VALUES (?, ?, ?, ?)", sheetId,
                planId, on, amount);
    }

    public void pause(String sheetId, long planId, LocalDate on) {
        jdbc.update("INSERT INTO plan_pause (sheet_id, plan_id, paused_on) VALUES (?, ?, ?)", sheetId, planId, on);
    }

    public void resume(long planId, LocalDate on) {
        jdbc.update("UPDATE plan_pause SET resumed_on = ? WHERE plan_id = ? AND resumed_on IS NULL", on, planId);
    }

    public long add(String sheetId, long personId, BigDecimal amount, LocalDate start, int every, Integer day, LocalDate end,
            String targetSheet) {
        org.springframework.jdbc.support.GeneratedKeyHolder keys = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(c -> {
            java.sql.PreparedStatement ps = c.prepareStatement("INSERT INTO plan (sheet_id, person_id, amount, start_date,"
                    + " every_days, end_date, day_of_month, target_sheet) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setBigDecimal(3, amount);
            ps.setDate(4, java.sql.Date.valueOf(start));
            ps.setInt(5, every);
            ps.setDate(6, java.sql.Date.valueOf(end));
            if (day == null) ps.setNull(7, java.sql.Types.INTEGER); else ps.setInt(7, day);
            ps.setString(8, targetSheet);
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    /** Whether the plan has already made a claim for this plan date. */
    public boolean made(long planId, LocalDate on) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM plan_claim WHERE plan_id = ? AND on_date = ?",
                Integer.class, planId, on);
        return n != null && n > 0;
    }

    /** The ids of the claims the plan has made, in plan-date order. */
    public List<Long> madeClaims(long planId) {
        return jdbc.query("SELECT claim_id FROM plan_claim WHERE plan_id = ? ORDER BY on_date, id",
                (rs, n) -> rs.getLong(1), planId);
    }

    public void recordMade(String sheetId, long planId, LocalDate on, long claimId) {
        jdbc.update("INSERT INTO plan_claim (sheet_id, plan_id, on_date, claim_id) VALUES (?, ?, ?, ?)", sheetId,
                planId, on, claimId);
    }

    /** Hold the sheet's plans while a generate runs, so two at once do not make the same claim twice. */
    public void lockSheet(String sheetId) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", String.class, sheetId);
    }
}
