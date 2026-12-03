package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Optional;
import net.officefloor.hq.app.pool.PoolCutFreezer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Stores the periods of each sheet. */
@Repository
public class PeriodRepository {

    private static final RowMapper<PeriodResponse> ROW = (rs, n) -> new PeriodResponse(rs.getString("name"),
            rs.getDate("from_date").toLocalDate().toString(), rs.getDate("to_date").toLocalDate().toString(),
            rs.getBoolean("closed"),
            rs.getBigDecimal("closed_total") == null ? null : rs.getBigDecimal("closed_total").setScale(2).toPlainString(),
            Map.of(), rs.getBoolean("soft_closed"), (Integer) rs.getObject("claim_cap"), Map.of(), Map.of(),
            rs.getBoolean("locked"), rs.getLong("id"));

    private final JdbcTemplate jdbc;
    private final ObjectProvider<PoolCutFreezer> freezer;

    public PeriodRepository(JdbcTemplate jdbc, ObjectProvider<PoolCutFreezer> freezer) {
        this.jdbc = jdbc;
        this.freezer = freezer;
    }

    /** The pools as they stood when each closed or soft-closed period of the sheet was, by period name (JSON). */
    public Map<String, String> frozenPoolCuts(String sheetId) {
        Map<String, String> out = new LinkedHashMap<>();
        jdbc.query("SELECT name, pool_cuts FROM period WHERE sheet_id = ? AND pool_cuts IS NOT NULL "
                + "AND (closed OR soft_closed) ORDER BY from_date, id", rs -> {
                    out.put(rs.getString("name"), rs.getString("pool_cuts"));
                }, sheetId);
        return out;
    }

    /** The sheet's periods, by from-date. */
    public List<PeriodResponse> list(String sheetId) {
        List<PeriodResponse> found = jdbc.query("SELECT id, name, from_date, to_date, closed, closed_total, soft_closed, claim_cap, locked FROM period WHERE sheet_id = ? ORDER BY from_date, id",
                ROW, sheetId);
        Map<String, Map<Long, String>> totals = new LinkedHashMap<>();
        Map<String, Map<Long, String>> carried = new LinkedHashMap<>();
        jdbc.query("SELECT p.name, t.person_id, t.total, t.carried FROM period_person_total t JOIN period p ON p.id = t.period_id "
                + "WHERE p.sheet_id = ? ORDER BY t.person_id", rs -> {
                    totals.computeIfAbsent(rs.getString("name"), k -> new LinkedHashMap<>()).put(rs.getLong("person_id"),
                            rs.getBigDecimal("total").setScale(2).toPlainString());
                    if (rs.getBigDecimal("carried") != null) {
                        carried.computeIfAbsent(rs.getString("name"), k -> new LinkedHashMap<>()).put(rs.getLong("person_id"),
                                rs.getBigDecimal("carried").setScale(2).toPlainString());
                    }
                }, sheetId);
        Map<String, Map<Long, String>> openings = new LinkedHashMap<>();
        jdbc.query("SELECT p.name, o.person_id, o.amount FROM period_opening o JOIN period p ON p.id = o.period_id "
                + "WHERE p.sheet_id = ? ORDER BY o.person_id", rs -> {
                    openings.computeIfAbsent(rs.getString("name"), k -> new LinkedHashMap<>()).put(rs.getLong("person_id"),
                            rs.getBigDecimal("amount").setScale(2).toPlainString());
                }, sheetId);
        return found.stream().map(p -> withTotals(p, totals.getOrDefault(p.name(), Map.of()),
                carried.getOrDefault(p.name(), Map.of()), openings.getOrDefault(p.name(), Map.of()))).toList();
    }

    private static PeriodResponse withTotals(PeriodResponse p, Map<Long, String> totals, Map<Long, String> carried,
            Map<Long, String> openings) {
        return new PeriodResponse(p.name(), p.from(), p.to(), p.closed(), p.closedTotal(), totals, p.soft(), p.cap(),
                carried, openings, p.locked(), p.added());
    }

    /** Add an amount to a person's opening balance for the sheet's period of a name. */
    public void addOpening(String sheetId, String periodName, long personId, BigDecimal amount) {
        String key = periodName.toLowerCase(Locale.ROOT);
        int added = jdbc.update("UPDATE period_opening SET amount = amount + ? WHERE person_id = ? AND period_id IN "
                + "(SELECT id FROM period WHERE sheet_id = ? AND name_key = ?)", amount, personId, sheetId, key);
        if (added == 0) {
            jdbc.update("INSERT INTO period_opening (period_id, person_id, amount) SELECT id, ?, ? FROM period "
                    + "WHERE sheet_id = ? AND name_key = ?", personId, amount, sheetId, key);
        }
    }

    /** Each person's opening balance for the sheet's period of a name, by person id. */
    public Map<Long, BigDecimal> openings(String sheetId, String periodName) {
        Map<Long, BigDecimal> found = new LinkedHashMap<>();
        jdbc.query("SELECT o.person_id, o.amount FROM period_opening o JOIN period p ON p.id = o.period_id "
                + "WHERE p.sheet_id = ? AND p.name_key = ?", rs -> {
                    found.put(rs.getLong("person_id"), rs.getBigDecimal("amount"));
                }, sheetId, periodName.toLowerCase(Locale.ROOT));
        return found;
    }

    /** Lock the sheet's row so that periods are added to it one at a time. */
    public void lockSheet(String sheetId) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", String.class, sheetId);
    }

    public boolean nameTaken(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND name_key = ?",
                Integer.class, sheetId, name.toLowerCase(Locale.ROOT));
        return n != null && n > 0;
    }

    /** The name of a period on the sheet that shares a day with from..to, or null. */
    public String overlapping(String sheetId, LocalDate from, LocalDate to) {
        List<String> found = jdbc.queryForList("SELECT name FROM period WHERE sheet_id = ? "
                + "AND from_date <= ? AND to_date >= ? ORDER BY from_date LIMIT 1", String.class,
                sheetId, Date.valueOf(to), Date.valueOf(from));
        return found.isEmpty() ? null : found.get(0);
    }

    public PeriodResponse add(String sheetId, String name, LocalDate from, LocalDate to) {
        return add(sheetId, name, from, to, null);
    }

    /** Add a period with a cap on each person's OPEN or PENDING claims in it (null for none). */
    public PeriodResponse add(String sheetId, String name, LocalDate from, LocalDate to, Integer cap) {
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date, claim_cap) VALUES (?, ?, ?, ?, ?)", sheetId,
                name, Date.valueOf(from), Date.valueOf(to), cap);
        return new PeriodResponse(name, from.toString(), to.toString(), false, null, Map.of(), false, cap);
    }

    /** The sheet's period whose dates contain the date, locked until the transaction ends; empty when none. */
    public Optional<PeriodResponse> lockContaining(String sheetId, LocalDate date) {
        return jdbc.query("SELECT id, name, from_date, to_date, closed, closed_total, soft_closed, claim_cap, locked FROM period "
                + "WHERE sheet_id = ? AND from_date <= ? AND to_date >= ? ORDER BY from_date LIMIT 1 FOR UPDATE", ROW,
                sheetId, Date.valueOf(date), Date.valueOf(date)).stream().findFirst();
    }

    /** The sheet's period of a name (without regard to case), locked until the transaction ends; empty when none. */
    public Optional<PeriodResponse> lockByName(String sheetId, String name) {
        return jdbc.query("SELECT id, name, from_date, to_date, closed, closed_total, soft_closed, claim_cap, locked FROM period WHERE sheet_id = ? "
                + "AND name_key = ? FOR UPDATE", ROW, sheetId, name.trim().toLowerCase(Locale.ROOT)).stream().findFirst();
    }

    /** The name of the sheet's period whose dates contain the date, or null when it is in none. */
    public String containing(String sheetId, LocalDate date) {
        List<String> found = jdbc.queryForList("SELECT name FROM period WHERE sheet_id = ? AND from_date <= ? "
                + "AND to_date >= ? ORDER BY from_date LIMIT 1", String.class, sheetId, Date.valueOf(date),
                Date.valueOf(date));
        return found.isEmpty() ? null : found.get(0);
    }

    /** Close a period, fixing its due-total and each person's due-total for it. */
    public void close(String sheetId, String name, BigDecimal total, Map<Long, BigDecimal> personTotals) {
        close(sheetId, name, total, personTotals, false);
    }

    /** Close (or, when soft, soft-close) a period, fixing its due-total and each person's due-total for it. */
    public void close(String sheetId, String name, BigDecimal total, Map<Long, BigDecimal> personTotals, boolean soft) {
        close(sheetId, name, total, personTotals, Map.of(), soft);
    }

    /**
     * Close (or, when soft, soft-close) a period, fixing its due-total and each person's due-total and carried
     * figure for it.
     */
    public void close(String sheetId, String name, BigDecimal total, Map<Long, BigDecimal> personTotals,
            Map<Long, BigDecimal> personCarried, boolean soft) {
        String key = name.toLowerCase(Locale.ROOT);
        // each pool member's cut for the period is fixed as it stands at this moment
        String to = jdbc.queryForList("SELECT to_date FROM period WHERE sheet_id = ? AND name_key = ?", Date.class,
                sheetId, key).stream().findFirst().map(d -> d.toLocalDate().toString()).orElse(null);
        String poolCuts = freezer.getObject().freeze(sheetId, name, to);
        jdbc.update("UPDATE period SET closed = ?, soft_closed = ?, closed_total = ?, pool_cuts = ? WHERE sheet_id = ? AND name_key = ?",
                !soft, soft, total, poolCuts, sheetId, key);
        jdbc.update("DELETE FROM period_person_total WHERE period_id IN (SELECT id FROM period WHERE sheet_id = ? AND name_key = ?)",
                sheetId, key);
        for (Map.Entry<Long, BigDecimal> e : personTotals.entrySet()) {
            jdbc.update("INSERT INTO period_person_total (period_id, person_id, total, carried) "
                    + "SELECT id, ?, ?, ? FROM period WHERE sheet_id = ? AND name_key = ?", e.getKey(), e.getValue(),
                    personCarried.get(e.getKey()), sheetId, key);
        }
    }

    /** Reopen a closed period: its due-total is live again. */
    public void reopen(String sheetId, String name) {
        jdbc.update("DELETE FROM period_person_total WHERE period_id IN (SELECT id FROM period WHERE sheet_id = ? AND name_key = ?)",
                sheetId, name.toLowerCase(Locale.ROOT));
        jdbc.update("UPDATE period SET closed = FALSE, soft_closed = FALSE, closed_total = NULL, pool_cuts = NULL WHERE sheet_id = ? AND name_key = ?",
                sheetId, name.toLowerCase(Locale.ROOT));
    }

    /** Lock or unlock a period: a locked period cannot be reopened. */
    public void setLocked(String sheetId, String name, boolean locked) {
        jdbc.update("UPDATE period SET locked = ? WHERE sheet_id = ? AND name_key = ?", locked, sheetId,
                name.toLowerCase(Locale.ROOT));
    }

    /** Whether the sheet's period of a name is locked (false when there is none). */
    /** The order the sheet's period of a name was added in (a larger number was added later); 0 when there is none. */
    public long added(String sheetId, String name) {
        List<Long> found = jdbc.queryForList("SELECT id FROM period WHERE sheet_id = ? AND name_key = ?",
                Long.class, sheetId, name.trim().toLowerCase(Locale.ROOT));
        return found.isEmpty() || found.get(0) == null ? 0L : found.get(0);
    }

    public boolean locked(String sheetId, String name) {
        List<Boolean> found = jdbc.queryForList("SELECT locked FROM period WHERE sheet_id = ? AND name_key = ?",
                Boolean.class, sheetId, name.trim().toLowerCase(Locale.ROOT));
        return !found.isEmpty() && Boolean.TRUE.equals(found.get(0));
    }

    /** Whether the sheet's period whose dates contain the date is soft-closed. */
    public boolean softClosedOn(String sheetId, LocalDate date) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND from_date <= ? "
                + "AND to_date >= ? AND soft_closed", Integer.class, sheetId, Date.valueOf(date), Date.valueOf(date));
        return n != null && n > 0;
    }

    /**
     * The name of a closed period on the sheet whose dates contain the date, or null. The period rows
     * containing the date are locked, so a claim change and a close of its period run one after the other.
     */
    public String closedOn(String sheetId, LocalDate date) {
        List<PeriodResponse> found = jdbc.query("SELECT id, name, from_date, to_date, closed, closed_total, soft_closed, claim_cap, locked FROM period "
                + "WHERE sheet_id = ? AND from_date <= ? AND to_date >= ? FOR UPDATE", ROW, sheetId,
                Date.valueOf(date), Date.valueOf(date));
        return found.stream().filter(PeriodResponse::closed).map(PeriodResponse::name).findFirst().orElse(null);
    }
}
