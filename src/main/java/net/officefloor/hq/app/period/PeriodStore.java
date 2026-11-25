package net.officefloor.hq.app.period;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Persists each sheet's periods. */
@Repository
public class PeriodStore {

    private final JdbcTemplate jdbc;

    public PeriodStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Row(long id, Period period) {
    }

    private static final RowMapper<Row> ROW = (rs, i) -> new Row(rs.getLong("id"), new Period(rs.getString("name"),
            rs.getDate("from_date").toLocalDate().toString(), rs.getDate("to_date").toLocalDate().toString(),
            rs.getBoolean("closed"), money(rs.getObject("closed_cents", Long.class)), Map.of(),
            rs.getBoolean("soft"), rs.getObject("claim_cap", Integer.class), Map.of(), Map.of(), rs.getBoolean("locked")));

    /** The periods with each closed one's per-person due-totals filled in. */
    private List<Period> withPeople(List<Row> rows) {
        List<Period> out = new ArrayList<>();
        for (Row r : rows) {
            Period p = r.period();
            Map<Long, String> openings = new LinkedHashMap<>();
            jdbc.query("SELECT person_id, SUM(cents) AS cents FROM opening_balance WHERE period_id = ?"
                    + " GROUP BY person_id ORDER BY person_id",
                    rs -> { openings.put(rs.getLong("person_id"), money(rs.getLong("cents"))); }, r.id());
            p = new Period(p.name(), p.from(), p.to(), p.closed(), p.closedTotal(), p.closedPeople(), p.soft(), p.cap(),
                    p.closedCarried(), openings, p.locked());
            if (p.closed() || p.soft()) {
                Map<Long, String> people = new LinkedHashMap<>();
                Map<Long, String> carried = new LinkedHashMap<>();
                jdbc.query("SELECT person_id, cents, carried_cents FROM period_person_total WHERE period_id = ?"
                        + " ORDER BY person_id", rs -> {
                            people.put(rs.getLong("person_id"), money(rs.getLong("cents")));
                            carried.put(rs.getLong("person_id"), money(rs.getLong("carried_cents")));
                        }, r.id());
                p = new Period(p.name(), p.from(), p.to(), p.closed(), p.closedTotal(), people, p.soft(), p.cap(),
                        carried, openings, p.locked());
            }
            out.add(p);
        }
        return out;
    }

    private static String money(Long cents) {
        if (cents == null) return null;
        long a = Math.abs(cents);
        return (cents < 0 ? "-" : "") + String.format("%d.%02d", a / 100, a % 100);
    }

    /** Each person's opening balance for the sheet's named period in cents (by person id); empty when
     *  none or no such period. */
    public Map<Long, Long> openingCents(String sheetId, String name) {
        Map<Long, Long> out = new LinkedHashMap<>();
        jdbc.query("SELECT o.person_id, SUM(o.cents) AS cents FROM opening_balance o JOIN period p ON p.id = o.period_id"
                + " WHERE p.sheet_id = ? AND p.name = ? GROUP BY o.person_id", rs -> {
                    out.put(rs.getLong("person_id"), rs.getLong("cents"));
                }, sheetId, name);
        return out;
    }

    /** Add an opening balance of {@code cents} for the person to the sheet's named period. */
    public void addOpening(String sheetId, String name, long personId, long cents, String user) {
        Long periodId = jdbc.queryForObject("SELECT id FROM period WHERE sheet_id = ? AND name = ?", Long.class,
                sheetId, name);
        jdbc.update("INSERT INTO opening_balance (period_id, person_id, cents, added_by) VALUES (?, ?, ?, ?)",
                periodId, personId, cents, user);
    }

    /** The sheet's periods, by from-date. */
    public List<Period> list(String sheetId) {
        return withPeople(jdbc.query("SELECT id, name, from_date, to_date, closed, closed_cents, soft, claim_cap, locked FROM period"
                + " WHERE sheet_id = ? ORDER BY from_date, id", ROW, sheetId));
    }

    /** The named period of the sheet; null when none. */
    public Period find(String sheetId, String name) {
        List<Period> found = withPeople(jdbc.query("SELECT id, name, from_date, to_date, closed, closed_cents, soft, claim_cap, locked"
                + " FROM period WHERE sheet_id = ? AND name = ?", ROW, sheetId, name));
        return found.isEmpty() ? null : found.get(0);
    }

    /** Close (hard, or soft when {@code soft}) a period, fixing each person's due-total for it (cents
     *  by person id) and its due-total, their sum, and each person's carried figure for it. A hard close may follow a soft one (fixing the
     *  figures afresh); a soft close needs an open period. False when it is not in a state to close. */
    public boolean close(String sheetId, String name, Map<Long, Long> byPerson, Map<Long, Long> carried, String user,
            boolean soft) {
        return close(sheetId, name, byPerson, carried, Map.of(), user, soft);
    }

    /** Close as {@link #close(String, String, Map, Map, String, boolean)}, also fixing each pool member's
     *  cut for the period as it stands now ({@code poolCuts}: by pool name, then member key). */
    public boolean close(String sheetId, String name, Map<Long, Long> byPerson, Map<Long, Long> carried,
            Map<String, Map<String, String>> poolCuts, String user, boolean soft) {
        long cents = 0;
        for (long c : byPerson.values()) cents += c;
        String guard = soft ? " AND closed = FALSE AND soft = FALSE" : " AND closed = FALSE";
        if (jdbc.update("UPDATE period SET closed = ?, soft = ?, closed_cents = ?, closed_by = ?"
                + " WHERE sheet_id = ? AND name = ?" + guard, !soft, soft, cents, user, sheetId, name) != 1)
            return false;
        Long periodId = jdbc.queryForObject("SELECT id FROM period WHERE sheet_id = ? AND name = ?", Long.class,
                sheetId, name);
        jdbc.update("DELETE FROM period_person_total WHERE period_id = ?", periodId);
        for (Map.Entry<Long, Long> e : byPerson.entrySet())
            jdbc.update("INSERT INTO period_person_total (period_id, person_id, cents, carried_cents) VALUES (?, ?, ?, ?)",
                    periodId, e.getKey(), e.getValue(), carried.getOrDefault(e.getKey(), 0L));
        jdbc.update("DELETE FROM period_pool_cut WHERE period_id = ?", periodId);
        for (Map.Entry<String, Map<String, String>> pool : poolCuts.entrySet())
            for (Map.Entry<String, String> m : pool.getValue().entrySet())
                jdbc.update("INSERT INTO period_pool_cut (period_id, pool_name, member_key, cut) VALUES (?, ?, ?, ?)",
                        periodId, pool.getKey(), m.getKey(), m.getValue() == null ? "" : m.getValue());
        return true;
    }

    /** Each pool member's cut fixed when the sheet's named period was closed or soft-closed (by pool
     *  name, then member key); empty when it is open or none. */
    public Map<String, Map<String, String>> fixedPoolCuts(String sheetId, String name) {
        Map<String, Map<String, String>> out = new LinkedHashMap<>();
        jdbc.query("SELECT c.pool_name, c.member_key, c.cut FROM period_pool_cut c JOIN period p ON p.id = c.period_id"
                + " WHERE p.sheet_id = ? AND p.name = ? AND (p.closed = TRUE OR p.soft = TRUE)", rs -> {
                    out.computeIfAbsent(rs.getString("pool_name"), k -> new LinkedHashMap<>())
                            .put(rs.getString("member_key"), rs.getString("cut"));
                }, sheetId, name);
        return out;
    }

    /** Reopen a closed or soft-closed period, dropping its fixed due-total; false when it is neither. */
    public boolean reopen(String sheetId, String name) {
        jdbc.update("DELETE FROM period_pool_cut WHERE period_id IN"
                + " (SELECT id FROM period WHERE sheet_id = ? AND name = ? AND (closed = TRUE OR soft = TRUE) AND locked = FALSE)", sheetId, name);
        jdbc.update("DELETE FROM period_person_total WHERE period_id IN"
                + " (SELECT id FROM period WHERE sheet_id = ? AND name = ? AND (closed = TRUE OR soft = TRUE) AND locked = FALSE)", sheetId, name);
        return jdbc.update("UPDATE period SET closed = FALSE, soft = FALSE, closed_cents = NULL, closed_by = NULL"
                + " WHERE sheet_id = ? AND name = ? AND (closed = TRUE OR soft = TRUE) AND locked = FALSE", sheetId, name) == 1;
    }

    /** Lock (or unlock) a period; false when it is already in that state. */
    public boolean setLocked(String sheetId, String name, boolean locked) {
        return jdbc.update("UPDATE period SET locked = ? WHERE sheet_id = ? AND name = ? AND locked = ?",
                locked, sheetId, name, !locked) == 1;
    }

    /** The name of the soft-closed period whose dates contain the date; null when none does. */
    public String softClosedOn(String sheetId, LocalDate date) {
        List<String> found = jdbc.queryForList("SELECT name FROM period WHERE sheet_id = ? AND soft = TRUE"
                + " AND from_date <= ? AND to_date >= ?", String.class, sheetId, Date.valueOf(date), Date.valueOf(date));
        return found.isEmpty() ? null : found.get(0);
    }

    /** The name of the closed period whose dates contain the date; null when none does. */
    public String closedOn(String sheetId, LocalDate date) {
        List<String> found = jdbc.queryForList("SELECT name FROM period WHERE sheet_id = ? AND closed = TRUE"
                + " AND from_date <= ? AND to_date >= ?", String.class, sheetId, Date.valueOf(date), Date.valueOf(date));
        return found.isEmpty() ? null : found.get(0);
    }

    /** The period whose dates contain the date; null when none does. */
    public Period on(String sheetId, LocalDate date) {
        List<Period> found = withPeople(jdbc.query("SELECT id, name, from_date, to_date, closed, closed_cents, soft, claim_cap, locked"
                + " FROM period WHERE sheet_id = ? AND from_date <= ? AND to_date >= ?", ROW, sheetId, Date.valueOf(date),
                Date.valueOf(date)));
        return found.isEmpty() ? null : found.get(0);
    }

    /** The name of the period whose dates contain the date; null when none does. */
    public String nameOn(String sheetId, LocalDate date) {
        List<String> found = jdbc.queryForList("SELECT name FROM period WHERE sheet_id = ?"
                + " AND from_date <= ? AND to_date >= ?", String.class, sheetId, Date.valueOf(date), Date.valueOf(date));
        return found.isEmpty() ? null : found.get(0);
    }

    /** Add a period, refusing a name already on the sheet or dates overlapping another period. */
    public synchronized Period add(String sheetId, PeriodInput in) throws InvalidPeriodException {
        Integer named = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND name = ?",
                Integer.class, sheetId, in.name());
        if (named != null && named > 0)
            throw new InvalidPeriodException("A period named " + in.name() + " is already on the sheet.");
        List<String> overlapping = jdbc.queryForList(
                "SELECT name FROM period WHERE sheet_id = ? AND from_date <= ? AND to_date >= ? ORDER BY from_date",
                String.class, sheetId, Date.valueOf(in.to()), Date.valueOf(in.from()));
        if (!overlapping.isEmpty())
            throw new InvalidPeriodException("The dates overlap period " + overlapping.get(0) + ".");
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date, added_by, claim_cap) VALUES (?, ?, ?, ?, ?, ?)",
                sheetId, in.name(), Date.valueOf(in.from()), Date.valueOf(in.to()), in.user(), in.cap());
        return new Period(in.name(), in.from().toString(), in.to().toString(), false, null, Map.of(), false, in.cap(), Map.of(), Map.of(), false);
    }

    /** Add one period per month from the first to the last month (each its first to last day,
     *  named yyyy-mm), leaving out a month whose name is taken or whose days overlap a period.
     *  The periods made, in month order. */
    public synchronized List<Period> generateMonths(String sheetId, java.time.YearMonth first,
            java.time.YearMonth last, String user) {
        List<Period> made = new ArrayList<>();
        for (java.time.YearMonth m = first; !m.isAfter(last); m = m.plusMonths(1)) {
            String name = m.toString();
            LocalDate from = m.atDay(1);
            LocalDate to = m.atEndOfMonth();
            try {
                made.add(add(sheetId, new PeriodInput(name, from, to, user)));
            } catch (InvalidPeriodException e) {
                /* name taken or days overlap: this month is left out */
            }
        }
        return made;
    }

    /** Add the four calendar quarters of the year (each its first to last day, named yyyy-Q1..yyyy-Q4),
     *  leaving out a quarter whose name is taken or whose days overlap a period. The periods made, in
     *  quarter order. */
    public synchronized List<Period> generateQuarters(String sheetId, int year, String user) {
        List<Period> made = new ArrayList<>();
        for (int q = 1; q <= 4; q++) {
            java.time.YearMonth first = java.time.YearMonth.of(year, q * 3 - 2);
            LocalDate from = first.atDay(1);
            LocalDate to = first.plusMonths(2).atEndOfMonth();
            try {
                made.add(add(sheetId, new PeriodInput(String.format("%04d", year) + "-Q" + q, from, to, user)));
            } catch (InvalidPeriodException e) {
                /* name taken or days overlap: this quarter is left out */
            }
        }
        return made;
    }

    /** A sheet's last rollover: its id, old fiscal year (FY&lt;yyyy&gt;), who made it, on which
     *  sheet-today, and whether it has been undone. */
    public record Rollover(long id, String fy, String by, LocalDate on, boolean undone) {
    }

    /** Record a rollover of the old fiscal year made by the user on the sheet-today; its id. */
    public long startRollover(String sheetId, String fy, String user, LocalDate on) {
        org.springframework.jdbc.support.GeneratedKeyHolder keys = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(c -> {
            java.sql.PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO rollover (sheet_id, fy, rolled_by, rolled_on) VALUES (?, ?, ?, ?)", new String[] { "id" });
            ps.setString(1, sheetId);
            ps.setString(2, fy);
            ps.setString(3, user);
            ps.setDate(4, Date.valueOf(on));
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    /** Mark the sheet's named periods as made by the rollover. */
    public void markRolloverPeriods(String sheetId, long rolloverId, List<Period> made) {
        for (Period p : made)
            jdbc.update("UPDATE period SET rollover_id = ? WHERE sheet_id = ? AND name = ?", rolloverId, sheetId, p.name());
    }

    /** Add an opening balance as {@link #addOpening} does, set by the rollover. */
    public void addRolloverOpening(String sheetId, String name, long personId, long cents, String user, long rolloverId) {
        Long periodId = jdbc.queryForObject("SELECT id FROM period WHERE sheet_id = ? AND name = ?", Long.class,
                sheetId, name);
        jdbc.update("INSERT INTO opening_balance (period_id, person_id, cents, added_by, rollover_id) VALUES (?, ?, ?, ?, ?)",
                periodId, personId, cents, user, rolloverId);
    }

    /** Whether the sheet's fiscal year (FY&lt;yyyy&gt;) has been rolled over and not undone. */
    public boolean rolledOver(String sheetId, String fy) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM rollover WHERE sheet_id = ? AND fy = ? AND undone = FALSE",
                Integer.class, sheetId, fy);
        return n != null && n > 0;
    }

    /** The sheet's last rollover; null when none. */
    public Rollover lastRollover(String sheetId) {
        List<Rollover> found = jdbc.query("SELECT id, fy, rolled_by, rolled_on, undone FROM rollover WHERE sheet_id = ?"
                + " ORDER BY id DESC LIMIT 1", (rs, i) -> new Rollover(rs.getLong("id"), rs.getString("fy"),
                        rs.getString("rolled_by"), rs.getDate("rolled_on").toLocalDate(), rs.getBoolean("undone")),
                sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** How many claims (not deleted) of the sheet belong to a period the rollover made. */
    public int claimsInRolloverPeriods(String sheetId, long rolloverId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim c WHERE c.sheet_id = ? AND c.status <> 'DELETED'"
                + " AND EXISTS (SELECT 1 FROM period p WHERE p.sheet_id = c.sheet_id AND p.rollover_id = ?"
                + " AND p.from_date <= c.claim_date AND p.to_date >= c.claim_date)", Integer.class, sheetId, rolloverId);
        return n == null ? 0 : n;
    }

    /** Undo the rollover: take back the opening balances it set, remove the periods it made (with
     *  everything fixed on them) and mark it undone. */
    public void undoRollover(String sheetId, long rolloverId) {
        jdbc.update("DELETE FROM opening_balance WHERE rollover_id = ?", rolloverId);
        String made = " IN (SELECT id FROM period WHERE sheet_id = ? AND rollover_id = ?)";
        jdbc.update("DELETE FROM opening_balance WHERE period_id" + made, sheetId, rolloverId);
        jdbc.update("DELETE FROM period_person_total WHERE period_id" + made, sheetId, rolloverId);
        jdbc.update("DELETE FROM period_pool_cut WHERE period_id" + made, sheetId, rolloverId);
        jdbc.update("DELETE FROM period WHERE sheet_id = ? AND rollover_id = ?", sheetId, rolloverId);
        jdbc.update("UPDATE rollover SET undone = TRUE WHERE id = ?", rolloverId);
    }
}
