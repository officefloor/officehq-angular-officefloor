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
        return jdbc.query("SELECT p.id, p.sheet_id, p.person_id, p.amount, p.start_date, p.every_days, p.day_of_month, p.end_date,"
                + " (SELECT COUNT(*) FROM plan_claim c WHERE c.plan_id = p.id) AS generated"
                + " FROM plan p WHERE p.sheet_id = ? ORDER BY p.id",
                (rs, n) -> new Plan(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getBigDecimal(4),
                        rs.getObject(5, LocalDate.class), rs.getObject(6, Integer.class), rs.getObject(7, Integer.class),
                        rs.getObject(8, LocalDate.class), rs.getInt(9)),
                sheetId);
    }

    /** Add a plan, after the sheet's others. */
    public void add(String sheetId, long personId, BigDecimal amount, LocalDate start, Integer every, Integer day,
            LocalDate end) {
        jdbc.update("INSERT INTO plan (sheet_id, person_id, amount, start_date, every_days, day_of_month, end_date)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)", sheetId, personId, amount, start, every, day, end);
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
}
