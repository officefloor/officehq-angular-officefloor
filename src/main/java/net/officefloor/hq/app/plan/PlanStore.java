package net.officefloor.hq.app.plan;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each sheet's plans and the dates each plan has made its claim for. */
@Repository
public class PlanStore {

    private static final String SELECT = "SELECT p.id, p.person_id, p.cents, p.start_on, p.every_days, p.day_of_month, p.end_on,"
            + " (SELECT COUNT(*) FROM plan_claim c WHERE c.plan_id = p.id) FROM plan p";

    private final JdbcTemplate jdbc;

    public PlanStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's plans, in the order they were added. */
    public List<Plan> list(String sheetId) {
        return jdbc.query(SELECT + " WHERE p.sheet_id = ? ORDER BY p.id",
                (rs, i) -> new Plan(rs.getLong(1), rs.getLong(2), Claim.money(rs.getLong(3)),
                        rs.getDate(4).toLocalDate().toString(), (Integer) rs.getObject(5, Integer.class),
                        (Integer) rs.getObject(6, Integer.class), rs.getDate(7).toLocalDate().toString(),
                        rs.getInt(8)),
                sheetId);
    }

    /** Add a plan, every N days or monthly on a day of the month (the other null); its id. */
    public synchronized long add(String sheetId, long personId, long cents, LocalDate start, Integer every,
            Integer day, LocalDate end, String user) {
        jdbc.update("INSERT INTO plan (sheet_id, person_id, cents, start_on, every_days, day_of_month, end_on,"
                + " created_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", sheetId, personId, cents, Date.valueOf(start),
                every, day, Date.valueOf(end), user);
        return jdbc.queryForObject("SELECT MAX(id) FROM plan WHERE sheet_id = ?", Long.class, sheetId);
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
}
