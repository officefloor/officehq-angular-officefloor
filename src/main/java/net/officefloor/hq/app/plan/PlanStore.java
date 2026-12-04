package net.officefloor.hq.app.plan;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;

/** The stored plans: per sheet, listed in the order they were added, each with the dates it has made claims for. */
@Service
public class PlanStore {
    private static final String COLUMNS = "p.id, p.person_id, p.amount, p.start_date, p.every_days, p.end_date, "
            + "(SELECT COUNT(*) FROM plan_claim c WHERE c.plan_id = p.id), p.month_day";

    private final JdbcTemplate jdbc;
    private final SheetStore sheets;

    public PlanStore(JdbcTemplate jdbc, SheetStore sheets) {
        this.jdbc = jdbc;
        this.sheets = sheets;
    }

    /** The sheet's plans, each with its next dates by the sheet's today. */
    public List<Plan> list(String sheetId) {
        LocalDate today = sheets.today(sheetId);
        return jdbc.query("SELECT " + COLUMNS + " FROM plan p WHERE p.sheet_id = ? ORDER BY p.id",
                (rs, i) -> {
                    String start = rs.getDate(4).toLocalDate().toString();
                    Integer every = rs.getObject(5, Integer.class);
                    Integer day = rs.getObject(8, Integer.class);
                    String end = rs.getDate(6).toLocalDate().toString();
                    return new Plan(rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3).setScale(2).toPlainString(),
                            start, every, day, end, rs.getInt(7), Plan.nextDates(start, every, day, end, today));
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
                    "INSERT INTO plan (sheet_id, person_id, amount, start_date, every_days, end_date, month_day) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    new String[] { "ID" });
            ps.setString(1, sheetId);
            ps.setLong(2, personId);
            ps.setBigDecimal(3, fields.amount());
            ps.setDate(4, Date.valueOf(fields.start()));
            ps.setObject(5, fields.every(), java.sql.Types.INTEGER);
            ps.setDate(6, Date.valueOf(fields.end()));
            ps.setObject(7, fields.day(), java.sql.Types.INTEGER);
            return ps;
        }, keys);
        return find(sheetId, keys.getKey().longValue());
    }

    /** The plan dates the plan has already made a claim for. */
    public Set<LocalDate> madeDates(long planId) {
        return new HashSet<>(jdbc.query("SELECT claim_date FROM plan_claim WHERE plan_id = ?",
                (rs, i) -> rs.getDate(1).toLocalDate(), planId));
    }

    public void recordMade(long planId, LocalDate date, long claimId) {
        jdbc.update("INSERT INTO plan_claim (plan_id, claim_date, claim_id) VALUES (?, ?, ?)", planId,
                Date.valueOf(date), claimId);
    }
}
