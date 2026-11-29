package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** Data access for the plans on a sheet and the claims they have made. */
@Repository
public class PlanRepository {

    private final JdbcTemplate jdbc;

    public PlanRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Whether the sheet has been loaded (and so exists). */
    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    public LocalDate today(String sheetId) {
        return jdbc.queryForObject("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId).toLocalDate();
    }

    /** Locks the sheet so generates (and adds) on it run one after the other. */
    public void lockSheet(String sheetId) {
        jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", rs -> {
        }, sheetId);
    }

    private static final String SELECT = "SELECT p.id, p.sheet_id, p.person_id, p.amount, p.start_date, p.every_days, p.month_day, p.end_date,"
            + " (SELECT COUNT(*) FROM plan_claim c WHERE c.plan_id = p.id%s) FROM plan p"
            + " JOIN person r ON r.id = p.person_id AND r.sheet_id = p.sheet_id WHERE p.sheet_id = ?";

    private static final RowMapper<Plan> ROW = (rs, n) -> new Plan(rs.getLong(1), rs.getString(2), rs.getLong(3),
            rs.getBigDecimal(4).setScale(2), rs.getDate(5).toLocalDate(), rs.getObject(6, Integer.class), rs.getObject(7, Integer.class),
            rs.getDate(8).toLocalDate(), rs.getInt(9));

    /** The plans of the people on the sheet, in the order they were added. */
    public List<Plan> list(String sheetId) {
        return jdbc.query(String.format(SELECT, "") + " ORDER BY p.id", ROW, sheetId);
    }

    /** The plans as they stood at the end of the last change made while the sheet's today was on or before the date. */
    public List<Plan> listAsOf(String sheetId, LocalDate date) {
        Date d = Date.valueOf(date);
        return jdbc.query(String.format(SELECT, " AND c.made_on <= ?") + " AND p.made_on <= ? ORDER BY p.id", ROW, d,
                sheetId, d);
    }

    public Plan find(String sheetId, long id) {
        return jdbc.query(String.format(SELECT, "") + " AND p.id = ?", ROW, sheetId, id).stream().findFirst().orElse(null);
    }

    /** Adds the plan to the person, made on the sheet's today. */
    public Plan insert(String sheetId, long personId, BigDecimal amount, LocalDate start, Integer every, Integer day, LocalDate end, String by) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement("INSERT INTO plan (sheet_id, person_id, amount, start_date, every_days, month_day, end_date,"
                    + " created_by, made_on) VALUES (?, ?, ?, ?, ?, ?, ?, ?, (SELECT today FROM sheet WHERE id = ?))",
                    new String[] { "id" });
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setBigDecimal(3, amount);
            ps.setDate(4, Date.valueOf(start));
            ps.setObject(5, every, java.sql.Types.INTEGER);
            ps.setObject(6, day, java.sql.Types.INTEGER);
            ps.setDate(7, Date.valueOf(end));
            ps.setString(8, by);
            ps.setString(9, sheetId);
            return ps;
        }, keys);
        return find(sheetId, keys.getKey().longValue());
    }

    /** The plan dates the plan has made a claim for. */
    public Set<LocalDate> madeDates(long planId) {
        return new HashSet<>(jdbc.query("SELECT plan_date FROM plan_claim WHERE plan_id = ?",
                (rs, n) -> rs.getDate(1).toLocalDate(), planId));
    }

    /** Notes that the plan made the claim for the plan date, on the sheet's today. */
    public void made(String sheetId, long planId, LocalDate date, long claimId) {
        jdbc.update("INSERT INTO plan_claim (plan_id, sheet_id, plan_date, claim_id, made_on)"
                + " VALUES (?, ?, ?, ?, (SELECT today FROM sheet WHERE id = ?))",
                planId, sheetId, Date.valueOf(date), claimId, sheetId);
    }
}
