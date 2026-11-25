package net.officefloor.hq.app.plan;

import java.sql.Date;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each sheet's plans and the dates each plan has made its claim for. */
@Repository
public class PlanStore {

    private static final String SELECT = "SELECT p.id, p.person_id, p.cents, p.start_on, p.every_days, p.day_of_month, p.end_on,"
            + " p.target_sheet, (SELECT COUNT(*) FROM plan_claim c WHERE c.plan_id = p.id) FROM plan p";

    private final JdbcTemplate jdbc;

    public PlanStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's plans, in the order they were added. */
    public List<Plan> list(String sheetId) {
        List<Date> found = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId);
        LocalDate today = found.isEmpty() ? null : net.officefloor.hq.app.preview.PreviewDate.or(found.get(0).toLocalDate());
        List<Plan> plans = jdbc.query(SELECT + " WHERE p.sheet_id = ? ORDER BY p.id",
                (rs, i) -> new Plan(rs.getLong(1), rs.getLong(2), Claim.money(rs.getLong(3)),
                        rs.getDate(4).toLocalDate().toString(), (Integer) rs.getObject(5, Integer.class),
                        (Integer) rs.getObject(6, Integer.class), rs.getDate(7).toLocalDate().toString(),
                        rs.getInt(9), "", false, List.of(), rs.getString(8)),
                sheetId);
        return plans.stream().map(p -> {
            List<Plan.Pause> pauses = pauses(p.id());
            boolean paused = pauses.stream().anyMatch(x -> x.to() == null);
            return new Plan(p.id(), p.personId(), p.amount(), p.start(), p.every(), p.day(), p.end(),
                    p.generated(), today == null ? "" : nextDates(p, today, pauses), paused, changes(p.id()), p.targetSheet());
        }).toList();
    }

    /** The first five plan dates after today and on or before the plan's end that no pause skips,
     *  comma and space separated. */
    static String nextDates(Plan plan, LocalDate today, List<Plan.Pause> pauses) {
        LocalDate end = LocalDate.parse(plan.end());
        List<String> out = new java.util.ArrayList<>();
        if (plan.day() != null) {
            LocalDate start = LocalDate.parse(plan.start());
            YearMonth m = YearMonth.from(start.isAfter(today) ? start : today);
            for (; out.size() < 5 && !m.atDay(1).isAfter(end); m = m.plusMonths(1)) {
                LocalDate d = m.atDay(Math.min(plan.day(), m.lengthOfMonth()));
                if (d.isBefore(start) || !d.isAfter(today) || d.isAfter(end) || Plan.skipped(pauses, d)) continue;
                out.add(d.toString());
            }
        } else if (plan.every() != null && plan.every() > 0) {
            LocalDate d = LocalDate.parse(plan.start());
            if (!d.isAfter(today)) {
                long steps = java.time.temporal.ChronoUnit.DAYS.between(d, today) / plan.every() + 1;
                d = d.plusDays(steps * plan.every());
            }
            for (; out.size() < 5 && !d.isAfter(end); d = d.plusDays(plan.every()))
                if (!Plan.skipped(pauses, d)) out.add(d.toString());
        }
        return String.join(", ", out);
    }

    /** Add a plan, every N days or monthly on a day of the month (the other null); its id. */
    public synchronized long add(String sheetId, long personId, long cents, LocalDate start, Integer every,
            Integer day, LocalDate end, String targetSheet, String user) {
        jdbc.update("INSERT INTO plan (sheet_id, person_id, cents, start_on, every_days, day_of_month, end_on,"
                + " target_sheet, created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)", sheetId, personId, cents,
                Date.valueOf(start), every, day, Date.valueOf(end), targetSheet, user);
        return jdbc.queryForObject("SELECT MAX(id) FROM plan WHERE sheet_id = ?", Long.class, sheetId);
    }

    /** Whether the sheet is a descendant of the ancestor: reached by walking down the sheets naming
     *  it as their parent, and theirs (the ancestor itself never). */
    public boolean isDescendant(String ancestor, String sheet) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(ancestor);
        java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>();
        queue.add(ancestor);
        while (!queue.isEmpty()) {
            for (String child : jdbc.queryForList("SELECT id FROM sheet WHERE parent_id = ?", String.class,
                    queue.poll())) {
                if (child.equals(sheet)) return true;
                if (seen.add(child)) queue.add(child);
            }
        }
        return false;
    }

    /** The id of the person on the sheet with this name, ignoring case; null when there is none. */
    public Long personNamed(String sheetId, String name) {
        if (name == null) return null;
        List<Long> found = jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ? AND name_key = LOWER(?) ORDER BY id",
                Long.class, sheetId, name);
        return found.isEmpty() ? null : found.get(0);
    }

    /** Whether the plan has made its claim for the date. */
    public boolean made(long planId, LocalDate on) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM plan_claim WHERE plan_id = ? AND on_date = ?",
                Integer.class, planId, Date.valueOf(on));
        return n != null && n > 0;
    }

    /** Record the claim the plan made for the date. */
    public void recordMade(long planId, LocalDate on, long claimId) {
        jdbc.update("INSERT INTO plan_claim (plan_id, on_date, claim_id) VALUES (?, ?, ?)", planId,
                Date.valueOf(on), claimId);
    }

    /** A claim a plan made: the sheet it is on and its id. */
    public record MadeClaim(String sheetId, long claimId) {
    }

    /** The claims the plan made that are still DRAFT, by the date they were made for. */
    public List<MadeClaim> madeDrafts(long planId) {
        return jdbc.query("SELECT c.sheet_id, c.id FROM plan_claim m JOIN claim c ON c.id = m.claim_id"
                + " WHERE m.plan_id = ? AND c.status = 'DRAFT' ORDER BY m.on_date",
                (rs, i) -> new MadeClaim(rs.getString(1), rs.getLong(2)), planId);
    }

    /** The plan's pauses, oldest first. */
    public List<Plan.Pause> pauses(long planId) {
        return jdbc.query("SELECT paused_on, resumed_on FROM plan_pause WHERE plan_id = ? ORDER BY id",
                (rs, i) -> new Plan.Pause(rs.getDate(1).toLocalDate(),
                        rs.getDate(2) == null ? null : rs.getDate(2).toLocalDate()),
                planId);
    }

    /** The sheet's plan with the id: its person, start; null when there is none. */
    public Plan find(String sheetId, long planId) {
        return list(sheetId).stream().filter(p -> p.id() == planId).findFirst().orElse(null);
    }

    /** Pause the plan from the day. */
    public void pause(long planId, LocalDate on, String user) {
        jdbc.update("INSERT INTO plan_pause (plan_id, paused_on, paused_by) VALUES (?, ?, ?)", planId,
                Date.valueOf(on), user);
    }

    /** Resume the plan's open pause on the day. */
    public void resume(long planId, LocalDate on, String user) {
        jdbc.update("UPDATE plan_pause SET resumed_on = ?, resumed_by = ? WHERE plan_id = ? AND resumed_on IS NULL",
                Date.valueOf(on), user, planId);
    }

    /** Change the plan's amount on the day: claims generated from then on take the new amount. */
    public void changeAmount(long planId, LocalDate on, long cents, String user) {
        jdbc.update("UPDATE plan SET cents = ? WHERE id = ?", cents, planId);
        jdbc.update("INSERT INTO plan_change (plan_id, changed_on, cents, changed_by) VALUES (?, ?, ?, ?)",
                planId, Date.valueOf(on), cents, user);
    }

    /** The plan's amount changes, oldest first, each as "<date> amount=<amount>". */
    public List<String> changes(long planId) {
        return jdbc.query("SELECT changed_on, cents FROM plan_change WHERE plan_id = ? ORDER BY id",
                (rs, i) -> rs.getDate(1).toLocalDate() + " amount=" + Claim.money(rs.getLong(2)), planId);
    }
}
