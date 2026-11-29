package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.pool.CutHistoryResponse;
import net.officefloor.hq.app.pool.PoolRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's periods. */
@Repository
public class PeriodRepository {

    private final JdbcTemplate jdbc;
    private final ChangeHistory history;

    public PeriodRepository(JdbcTemplate jdbc) {
        this(jdbc, null);
    }

    @Autowired
    public PeriodRepository(JdbcTemplate jdbc, ChangeHistory history) {
        this.jdbc = jdbc;
        this.history = history;
    }

    /** The sheet's periods, earliest first. */
    public List<PeriodResponse> list(String sheetId) {
        List<PeriodResponse> found = jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? ORDER BY from_date",
                PeriodRepository::row, sheetId);
        Map<String, Map<String, String>> totals = new HashMap<>();
        Map<String, Map<String, String>> carried = new HashMap<>();
        jdbc.query("SELECT period_name, person_id, total, carried FROM period_person_total WHERE sheet_id = ?", rs -> {
            totals.computeIfAbsent(rs.getString(1), k -> new LinkedHashMap<>())
                    .put(Long.toString(rs.getLong(2)), rs.getBigDecimal(3).setScale(2).toPlainString());
            BigDecimal c = rs.getBigDecimal(4);
            if (c != null)
                carried.computeIfAbsent(rs.getString(1), k -> new LinkedHashMap<>())
                        .put(Long.toString(rs.getLong(2)), c.setScale(2).toPlainString());
        }, sheetId);
        Map<String, Map<String, String>> openings = new HashMap<>();
        for (Map.Entry<String, Map<Long, BigDecimal>> e : openings(sheetId).entrySet()) {
            Map<String, String> m = new LinkedHashMap<>();
            e.getValue().forEach((k, v) -> m.put(Long.toString(k), v.toPlainString()));
            openings.put(e.getKey(), m);
        }
        return found.stream().map(p -> withTotals(p, totals.get(p.name()), carried.get(p.name()),
                openings.get(p.name()))).toList();
    }

    private static PeriodResponse withTotals(PeriodResponse p, Map<String, String> totals, Map<String, String> carried,
            Map<String, String> openings) {
        return new PeriodResponse(p.name(), p.from(), p.to(), p.closed(), p.closedTotal(),
                totals == null ? Map.of() : totals, p.soft(), p.cap(), carried == null ? Map.of() : carried,
                openings == null ? Map.of() : openings, p.locked(), p.added());
    }

    /** Each person's opening balance per period (two decimals): by period name, then person id. */
    public Map<String, Map<Long, BigDecimal>> openings(String sheetId) {
        Map<String, Map<Long, BigDecimal>> found = new HashMap<>();
        jdbc.query("SELECT period_name, person_id, amount FROM opening_balance WHERE sheet_id = ? ORDER BY person_id",
                rs -> {
                    found.computeIfAbsent(rs.getString(1), k -> new LinkedHashMap<>())
                            .put(rs.getLong(2), rs.getBigDecimal(3).setScale(2));
                }, sheetId);
        return found;
    }

    /** Add an amount to a person's opening balance for a period of the sheet. */
    public void addOpening(String sheetId, String period, long personId, BigDecimal amount) {
        int n = jdbc.update("UPDATE opening_balance SET amount = amount + ? WHERE sheet_id = ? AND period_name = ?"
                + " AND person_id = ?", amount, sheetId, period, personId);
        if (n == 0)
            jdbc.update("INSERT INTO opening_balance (sheet_id, period_name, person_id, amount) VALUES (?, ?, ?, ?)",
                    sheetId, period, personId, amount);
    }

    /** Take an amount back from a person's opening balance for a period, removing it when it comes to zero. */
    public void takeOpening(String sheetId, String period, long personId, BigDecimal amount) {
        jdbc.update("UPDATE opening_balance SET amount = amount - ? WHERE sheet_id = ? AND period_name = ?"
                + " AND person_id = ?", amount, sheetId, period, personId);
        jdbc.update("DELETE FROM opening_balance WHERE sheet_id = ? AND period_name = ? AND person_id = ? AND amount = 0",
                sheetId, period, personId);
    }

    /** Remove a period of the sheet, with everything kept for it. */
    public void remove(String sheetId, String name) {
        jdbc.update("DELETE FROM period WHERE sheet_id = ? AND name = ?", sheetId, name);
    }

    /** Whether any claim of the sheet (in any state) is dated inside the period of this name. */
    public boolean hasClaims(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim c JOIN period p ON p.sheet_id = c.sheet_id"
                + " WHERE p.sheet_id = ? AND p.name = ? AND c.claim_date BETWEEN p.from_date AND p.to_date",
                Integer.class, sheetId, name);
        return n != null && n > 0;
    }

    private static final String COLUMNS = "name, from_date, to_date, closed, closed_total, soft_closed, cap, locked, added";

    private static PeriodResponse row(ResultSet rs, int n) throws SQLException {
        BigDecimal total = rs.getBigDecimal(5);
        return new PeriodResponse(rs.getString(1), rs.getDate(2).toLocalDate().toString(),
                rs.getDate(3).toLocalDate().toString(), rs.getBoolean(4),
                total == null ? null : total.setScale(2).toPlainString(), Map.of(), rs.getBoolean(6),
                rs.getObject(7) == null ? null : rs.getInt(7), Map.of(), Map.of(), rs.getBoolean(8),
                rs.getObject(9) == null ? null : rs.getLong(9));
    }

    /** The sheet's period of this name, or null. */
    public PeriodResponse find(String sheetId, String name) {
        List<PeriodResponse> found = jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND name = ?",
                PeriodRepository::row, sheetId, name);
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * Mark the period closed, keeping its due-total then and each person's due-total and carried figure
     * then (by person id).
     */
    public void close(String sheetId, String name, BigDecimal total, Map<Long, BigDecimal> personTotals,
            Map<Long, BigDecimal> personCarried) {
        fix(sheetId, name, true, false, total, personTotals, personCarried);
    }

    /**
     * Mark the period soft-closed, keeping its due-total then and each person's due-total and carried
     * figure then (by person id); claims dated inside it can still change.
     */
    public void softClose(String sheetId, String name, BigDecimal total, Map<Long, BigDecimal> personTotals,
            Map<Long, BigDecimal> personCarried) {
        fix(sheetId, name, false, true, total, personTotals, personCarried);
    }

    private void fix(String sheetId, String name, boolean closed, boolean soft, BigDecimal total,
            Map<Long, BigDecimal> personTotals, Map<Long, BigDecimal> personCarried) {
        jdbc.update("UPDATE period SET closed = ?, soft_closed = ?, closed_total = ? WHERE sheet_id = ? AND name = ?",
                closed, soft, total, sheetId, name);
        jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        for (Map.Entry<Long, BigDecimal> e : personTotals.entrySet())
            jdbc.update("INSERT INTO period_person_total (sheet_id, period_name, person_id, total, carried)"
                    + " VALUES (?, ?, ?, ?, ?)", sheetId, name, e.getKey(), e.getValue(),
                    personCarried.getOrDefault(e.getKey(), BigDecimal.ZERO.setScale(2)));
    }

    /** Mark the period locked (or unlocked): a locked period cannot be reopened. */
    public void setLocked(String sheetId, String name, boolean locked) {
        jdbc.update("UPDATE period SET locked = ? WHERE sheet_id = ? AND name = ?", locked, sheetId, name);
    }

    /** The sheet's period of this name with its fixed figures, or null. */
    public PeriodResponse findFull(String sheetId, String name) {
        return list(sheetId).stream().filter(p -> p.name().equals(name)).findFirst().orElse(null);
    }

    /** Mark the period open again: its due-total and each person's carried figure are live, no longer fixed. */
    public void reopen(String sheetId, String name) {
        jdbc.update("UPDATE period SET closed = FALSE, soft_closed = FALSE, closed_total = NULL WHERE sheet_id = ? AND name = ?",
                sheetId, name);
        jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        jdbc.update("DELETE FROM period_cut_snapshot WHERE sheet_id = ? AND period_name = ?", sheetId, name);
    }

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /**
     * Fix each pool member's cut for the period as the cut history shows it now, so closing it does not
     * change them: when its to-date is on or before the sheet's today, the pot, the pools with their members
     * and the people (retirement and holds) as they stood at the end of its to-date; otherwise as they stand
     * now. The cuts are worked out from them with the period's to-date as the day.
     */
    public void fixCuts(String sheetId, String name, String to) {
        LocalDate end = LocalDate.parse(to);
        List<Date> todays = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId);
        LocalDate today = todays.isEmpty() || todays.get(0) == null ? null : todays.get(0).toLocalDate();
        CutHistoryResponse snapshot = history != null && today != null && !end.isAfter(today)
                ? history.asOf(sheetId, end, j -> cutSnapshot(j, sheetId, name, to))
                : cutSnapshot(jdbc, sheetId, name, to);
        jdbc.update("DELETE FROM period_cut_snapshot WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        jdbc.update("INSERT INTO period_cut_snapshot (sheet_id, period_name, snapshot) VALUES (?, ?, ?)", sheetId,
                name, JSON.writeValueAsString(snapshot));
    }

    /** What a period's cuts depend on (the pot, the pools, the people), read through a template. */
    private static CutHistoryResponse cutSnapshot(JdbcTemplate j, String sheetId, String name, String to) {
        List<CutHistoryResponse.Person> people = new PersonRepository(j).list(sheetId).stream()
                .map(r -> new CutHistoryResponse.Person(r.id(), r.name(), r.retiredFrom(),
                        r.holds() == null ? List.of() : r.holds()))
                .toList();
        return new CutHistoryResponse(name, to, new SettingRepository(j).potSet(sheetId),
                new PoolRepository(j).list(sheetId), people);
    }

    /** The cuts fixed when each closed or soft-closed period of the sheet was closed, by period name. */
    public Map<String, CutHistoryResponse> fixedCuts(String sheetId) {
        Map<String, CutHistoryResponse> found = new HashMap<>();
        jdbc.query("SELECT period_name, snapshot FROM period_cut_snapshot WHERE sheet_id = ?", rs -> {
            found.put(rs.getString(1), JSON.readValue(rs.getString(2), CutHistoryResponse.class));
        }, sheetId);
        return found;
    }

    /**
     * Refuse a change to a claim whose due-by falls inside a closed period of the sheet. Holds the sheet's row first,
     * so a close and a claim change on the sheet never interleave.
     */
    public void requireOpen(String sheetId, LocalDate... dates) throws InvalidSheetException {
        lockSheet(sheetId);
        for (LocalDate date : dates) {
            if (date == null) continue;
            List<String> found = jdbc.query(
                    "SELECT name FROM period WHERE sheet_id = ? AND closed AND from_date <= ? AND to_date >= ? LIMIT 1",
                    (rs, n) -> rs.getString(1), sheetId, Date.valueOf(date), Date.valueOf(date));
            if (!found.isEmpty())
                throw new InvalidSheetException(
                        "Period " + found.get(0) + " is closed: claims due by " + date + " cannot be changed.");
        }
    }

    /** Hold the sheet's row until the transaction ends, so two period checks on a sheet never interleave. */
    public void lockSheet(String sheetId) {
        jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", (rs, n) -> rs.getString(1), sheetId);
    }

    /** The name of the sheet's period whose dates contain this date, or null when none does. */
    public String containing(String sheetId, LocalDate date) {
        List<String> found = jdbc.query(
                "SELECT name FROM period WHERE sheet_id = ? AND from_date <= ? AND to_date >= ? ORDER BY from_date LIMIT 1",
                (rs, n) -> rs.getString(1), sheetId, Date.valueOf(date), Date.valueOf(date));
        return found.isEmpty() ? null : found.get(0);
    }

    /** Whether the period whose dates contain this date is soft-closed. */
    public boolean softClosedOn(String sheetId, LocalDate date) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM period WHERE sheet_id = ? AND soft_closed AND from_date <= ? AND to_date >= ?",
                Integer.class, sheetId, Date.valueOf(date), Date.valueOf(date));
        return n != null && n > 0;
    }

    /** Whether the sheet has a period of this name. */
    public boolean nameTaken(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND name = ?",
                Integer.class, sheetId, name);
        return n != null && n > 0;
    }

    /** The name of a period of the sheet sharing a day with from..to (inclusive), or null when none does. */
    public String overlapping(String sheetId, LocalDate from, LocalDate to) {
        List<String> found = jdbc.query(
                "SELECT name FROM period WHERE sheet_id = ? AND from_date <= ? AND to_date >= ? ORDER BY from_date LIMIT 1",
                (rs, n) -> rs.getString(1), sheetId, Date.valueOf(to), Date.valueOf(from));
        return found.isEmpty() ? null : found.get(0);
    }

    public void add(String sheetId, String name, LocalDate from, LocalDate to) {
        add(sheetId, name, from, to, null);
    }

    /** Add a period with a cap on OPEN or PENDING claims per person (null for none). */
    public void add(String sheetId, String name, LocalDate from, LocalDate to, Integer cap) {
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date, cap) VALUES (?, ?, ?, ?, ?)",
                sheetId, name, Date.valueOf(from), Date.valueOf(to), cap);
    }

    /**
     * Refuse opening a claim of a person, due by this date, when the period containing the date caps
     * open claims per person and the person already has that many OPEN or PENDING claims due by a date
     * inside it.
     */
    public void requireUnderCap(String sheetId, long personId, LocalDate dueBy) throws InvalidSheetException {
        if (dueBy == null) return;
        List<PeriodResponse> found = jdbc.query(
                "SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND from_date <= ? AND to_date >= ?"
                        + " ORDER BY from_date LIMIT 1",
                PeriodRepository::row, sheetId, Date.valueOf(dueBy), Date.valueOf(dueBy));
        if (found.isEmpty() || found.get(0).cap() == null) return;
        PeriodResponse p = found.get(0);
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ?"
                + " AND status IN ('OPEN', 'PENDING') AND COALESCE(due_by, claim_date) BETWEEN ? AND ?",
                Integer.class, sheetId, personId, Date.valueOf(LocalDate.parse(p.from())), Date.valueOf(LocalDate.parse(p.to())));
        if (n != null && n >= p.cap())
            throw new InvalidSheetException("Period " + p.name() + " allows at most " + p.cap()
                    + " open claims per person: this person already has " + n + ".");
    }
}
