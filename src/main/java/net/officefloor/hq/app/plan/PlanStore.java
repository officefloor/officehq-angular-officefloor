package net.officefloor.hq.app.plan;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;

/** The stored plans: per sheet, listed in the order they were added, each with the dates it has made claims for. */
@Service
public class PlanStore {
    public static final String NO_PLAN = "No such plan on this sheet.";

    private static final String COLUMNS = "p.id, p.person_id, p.amount, p.start_date, p.every_days, p.end_date, "
            + "(SELECT COUNT(*) FROM plan_claim c WHERE c.plan_id = p.id), p.month_day, p.target_sheet";

    private final JdbcTemplate jdbc;
    private final SheetStore sheets;

    public PlanStore(JdbcTemplate jdbc, SheetStore sheets) {
        this.jdbc = jdbc;
        this.sheets = sheets;
    }

    /** The sheet's plans, each with its next dates by the sheet's today. */
    public List<Plan> list(String sheetId) {
        LocalDate today = sheets.today(sheetId);
        Map<Long, List<Plan.Pause>> pauses = new HashMap<>();
        jdbc.query("SELECT z.plan_id, z.paused_on, z.resumed_on FROM plan_pause z JOIN plan p ON p.id = z.plan_id "
                + "WHERE p.sheet_id = ? ORDER BY z.id", rs -> {
                    java.sql.Date until = rs.getDate(3);
                    pauses.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(new Plan.Pause(
                            rs.getDate(2).toLocalDate(), until == null ? null : until.toLocalDate()));
                }, sheetId);
        Map<Long, List<String>> changes = new HashMap<>();
        jdbc.query("SELECT x.plan_id, x.changed_on, x.amount FROM plan_change x JOIN plan p ON p.id = x.plan_id "
                + "WHERE p.sheet_id = ? ORDER BY x.id", rs -> {
                    changes.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(rs.getDate(2).toLocalDate()
                            + " amount=" + rs.getBigDecimal(3).setScale(2).toPlainString());
                }, sheetId);
        return jdbc.query("SELECT " + COLUMNS + " FROM plan p WHERE p.sheet_id = ? ORDER BY p.id",
                (rs, i) -> {
                    String start = rs.getDate(4).toLocalDate().toString();
                    Integer every = rs.getObject(5, Integer.class);
                    Integer day = rs.getObject(8, Integer.class);
                    String end = rs.getDate(6).toLocalDate().toString();
                    List<Plan.Pause> ps = List.copyOf(pauses.getOrDefault(rs.getLong(1), List.of()));
                    boolean paused = ps.stream().anyMatch(z -> z.until() == null);
                    return new Plan(rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3).setScale(2).toPlainString(),
                            start, every, day, end, rs.getInt(7), Plan.nextDates(start, every, day, end, ps, today),
                            paused, ps, List.copyOf(changes.getOrDefault(rs.getLong(1), List.of())),
                            rs.getString(9));
                },
                sheetId);
    }

    public Plan find(String sheetId, long id) {
        return list(sheetId).stream().filter(p -> p.id() == id).findFirst().orElse(null);
    }

    public Plan add(String sheetId, long personId, PlanFields fields) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO plan (sheet_id, person_id, amount, start_date, every_days, end_date, month_day, target_sheet) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setBigDecimal(3, fields.amount());
            ps.setDate(4, Date.valueOf(fields.start()));
            ps.setObject(5, fields.every(), java.sql.Types.INTEGER);
            ps.setDate(6, Date.valueOf(fields.end()));
            ps.setObject(7, fields.day(), java.sql.Types.INTEGER);
            ps.setString(8, fields.sheet());
            return ps;
        }, keys);
        return find(sheetId, keys.getKey().longValue());
    }

    /** The sheet's descendants (sheets naming it as parent, and theirs in turn), the sheet itself left out. */
    public java.util.Set<String> descendants(String sheetId) {
        java.util.Set<String> found = new java.util.TreeSet<>();
        java.util.Deque<String> todo = new java.util.ArrayDeque<>();
        todo.add(sheetId);
        while (!todo.isEmpty()) {
            for (String child : jdbc.queryForList("SELECT id FROM sheet WHERE parent = ?", String.class, todo.poll())) {
                if (!child.equals(sheetId) && found.add(child)) {
                    todo.add(child);
                }
            }
        }
        return found;
    }

    /** The plan dates the plan has already made a claim for. */
    public Set<LocalDate> madeDates(long planId) {
        return new HashSet<>(jdbc.query("SELECT claim_date FROM plan_claim WHERE plan_id = ?",
                (rs, i) -> rs.getDate(1).toLocalDate(), planId));
    }

    /** The ids of the claims the plan has made, in plan-date order. */
    public List<Long> madeClaimIds(long planId) {
        return jdbc.queryForList("SELECT claim_id FROM plan_claim WHERE plan_id = ? ORDER BY claim_date", Long.class,
                planId);
    }

    public void recordMade(long planId, LocalDate date, long claimId) {
        jdbc.update("INSERT INTO plan_claim (plan_id, claim_date, claim_id) VALUES (?, ?, ?)", planId,
                Date.valueOf(date), claimId);
    }

    /** The sheet's today. */
    public LocalDate today(String sheetId) {
        return sheets.today(sheetId);
    }

    /** Pause the plan from the given day. */
    public void pause(long planId, LocalDate on) {
        jdbc.update("INSERT INTO plan_pause (plan_id, paused_on) VALUES (?, ?)", planId, Date.valueOf(on));
    }

    /** End the plan's open pause on the given day (a resume before the day paused ends it on that day). */
    public void resume(long planId, LocalDate on) {
        jdbc.update("UPDATE plan_pause SET resumed_on = CASE WHEN paused_on > ? THEN paused_on ELSE ? END "
                + "WHERE plan_id = ? AND resumed_on IS NULL", Date.valueOf(on), Date.valueOf(on), planId);
    }

    /** Change the plan's amount on the given day: claims generated from then on take it. */
    public void changeAmount(long planId, LocalDate on, java.math.BigDecimal amount) {
        jdbc.update("UPDATE plan SET amount = ? WHERE id = ?", amount, planId);
        jdbc.update("INSERT INTO plan_change (plan_id, changed_on, amount) VALUES (?, ?, ?)", planId,
                Date.valueOf(on), amount);
    }

    /** A plan id from its path segment. */
    public static long id(String raw) throws net.officefloor.hq.app.sheet.InvalidSheetRequestException {
        try {
            return Long.parseLong(raw == null ? "" : raw.trim());
        } catch (NumberFormatException e) {
            throw new net.officefloor.hq.app.sheet.InvalidSheetRequestException(NO_PLAN);
        }
    }
}
