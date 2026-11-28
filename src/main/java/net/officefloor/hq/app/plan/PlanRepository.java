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

    /** The sheet's plans in the order added, each with how many claims it has made. */
    public List<PlanResponse> list(String sheetId) {
        return jdbc.query("SELECT p.id, p.person_id, p.amount, p.start_date, p.every_days, p.end_date, p.day_of_month,"
                + " (SELECT COUNT(*) FROM plan_claim c WHERE c.plan_id = p.id)"
                + " FROM plan p WHERE p.sheet_id = ? ORDER BY p.id",
                (rs, n) -> new PlanResponse(rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3).setScale(2).toPlainString(),
                        rs.getDate(4).toLocalDate().toString(), rs.getInt(5), (Integer) rs.getObject(7, Integer.class),
                        rs.getDate(6).toLocalDate().toString(), rs.getInt(8)),
                sheetId);
    }

    public long add(String sheetId, long personId, BigDecimal amount, LocalDate start, int every, Integer day, LocalDate end) {
        org.springframework.jdbc.support.GeneratedKeyHolder keys = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(c -> {
            java.sql.PreparedStatement ps = c.prepareStatement("INSERT INTO plan (sheet_id, person_id, amount, start_date,"
                    + " every_days, end_date, day_of_month) VALUES (?, ?, ?, ?, ?, ?, ?)", new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setBigDecimal(3, amount);
            ps.setDate(4, java.sql.Date.valueOf(start));
            ps.setInt(5, every);
            ps.setDate(6, java.sql.Date.valueOf(end));
            if (day == null) ps.setNull(7, java.sql.Types.INTEGER); else ps.setInt(7, day);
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

    public void recordMade(String sheetId, long planId, LocalDate on, long claimId) {
        jdbc.update("INSERT INTO plan_claim (sheet_id, plan_id, on_date, claim_id) VALUES (?, ?, ?, ?)", sheetId,
                planId, on, claimId);
    }

    /** Hold the sheet's plans while a generate runs, so two at once do not make the same claim twice. */
    public void lockSheet(String sheetId) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", String.class, sheetId);
    }
}
