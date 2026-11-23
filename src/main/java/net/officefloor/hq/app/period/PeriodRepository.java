package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for the periods on a sheet. */
@Repository
public class PeriodRepository {

    private static final String COLUMNS = "SELECT sheet_id, name, from_date, to_date, closed, closed_total, soft_closed, open_cap, locked FROM period ";

    private final JdbcTemplate jdbc;

    public PeriodRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Period map(ResultSet rs, int n) throws SQLException {
        return new Period(rs.getString("sheet_id"), rs.getString("name"),
                rs.getObject("from_date", LocalDate.class), rs.getObject("to_date", LocalDate.class),
                rs.getBoolean("closed"), rs.getBigDecimal("closed_total"), Map.of(),
                rs.getBoolean("soft_closed"), rs.getObject("open_cap", Integer.class), Map.of(),
                rs.getBoolean("locked"));
    }

    /** Attach each closed period's fixed per-person due-totals. */
    private List<Period> withPersonTotals(String sheetId, List<Period> periods) {
        if (periods.stream().noneMatch(Period::fixed)) {
            return periods;
        }
        Map<String, Map<Long, BigDecimal>> byPeriod = new LinkedHashMap<>();
        jdbc.query("SELECT period_name, person_id, total FROM period_person_total WHERE sheet_id = ? ORDER BY person_id",
                rs -> {
                    byPeriod.computeIfAbsent(rs.getString("period_name"), k -> new LinkedHashMap<>())
                            .put(rs.getLong("person_id"), rs.getBigDecimal("total"));
                }, sheetId);
        Map<String, Map<Long, BigDecimal>> carriedByPeriod = new LinkedHashMap<>();
        jdbc.query("SELECT period_name, person_id, carried FROM period_person_carried WHERE sheet_id = ? ORDER BY person_id",
                rs -> {
                    carriedByPeriod.computeIfAbsent(rs.getString("period_name"), k -> new LinkedHashMap<>())
                            .put(rs.getLong("person_id"), rs.getBigDecimal("carried"));
                }, sheetId);
        return periods.stream().map(p -> p.fixed()
                ? new Period(p.sheetId(), p.name(), p.from(), p.to(), p.closed(), p.closedTotal(),
                        Map.copyOf(byPeriod.getOrDefault(p.name(), Map.of())), p.soft(), p.cap(),
                        Map.copyOf(carriedByPeriod.getOrDefault(p.name(), Map.of())), p.locked())
                : p).toList();
    }

    /** The periods on the sheet, by from-date. */
    public List<Period> list(String sheetId) {
        return withPersonTotals(sheetId,
                jdbc.query(COLUMNS + "WHERE sheet_id = ? ORDER BY from_date, name", PeriodRepository::map, sheetId));
    }

    public Optional<Period> find(String sheetId, String name) {
        return withPersonTotals(sheetId,
                jdbc.query(COLUMNS + "WHERE sheet_id = ? AND name = ?", PeriodRepository::map, sheetId, name))
                .stream().findFirst();
    }

    /** Whether a period on the sheet shares a day with from..to (inclusive). */
    public boolean overlaps(String sheetId, LocalDate from, LocalDate to) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND from_date <= ? AND to_date >= ?",
                Integer.class, sheetId, to, from);
        return n != null && n > 0;
    }

    /** Hold the sheet's row until the transaction ends, so two adds on one sheet are checked one after the other. */
    public void lockSheet(String sheetId) {
        jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", (rs, n) -> rs.getString(1), sheetId);
    }

    public void insert(String sheetId, String name, LocalDate from, LocalDate to) {
        insert(sheetId, name, from, to, null);
    }

    /** Add a period with a cap on each person's OPEN or PENDING claims in it (null: none). */
    public void insert(String sheetId, String name, LocalDate from, LocalDate to, Integer cap) {
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date, open_cap) VALUES (?, ?, ?, ?, ?)",
                sheetId, name, from, to, cap);
    }

    /** The period on the sheet whose dates contain {@code date}, if any (open or closed). */
    public Optional<Period> on(String sheetId, LocalDate date) {
        return jdbc.query(COLUMNS + "WHERE sheet_id = ? AND from_date <= ? AND to_date >= ?",
                PeriodRepository::map, sheetId, date, date).stream().findFirst();
    }

    /** The closed period on the sheet whose dates contain {@code date}, if any. */
    public Optional<Period> closedOn(String sheetId, LocalDate date) {
        return jdbc.query(COLUMNS + "WHERE sheet_id = ? AND closed = TRUE AND from_date <= ? AND to_date >= ?",
                PeriodRepository::map, sheetId, date, date).stream().findFirst();
    }

    /** The soft-closed period on the sheet whose dates contain {@code date}, if any. */
    public Optional<Period> softClosedOn(String sheetId, LocalDate date) {
        return jdbc.query(COLUMNS + "WHERE sheet_id = ? AND soft_closed = TRUE AND from_date <= ? AND to_date >= ?",
                PeriodRepository::map, sheetId, date, date).stream().findFirst();
    }

    /** Close an open (or soft-closed) period with its fixed due-total and each person's; false when it is not there or already closed. */
    public boolean close(String sheetId, String name, BigDecimal total, Map<Long, BigDecimal> personTotals) {
        return close(sheetId, name, total, personTotals, Map.of(), false);
    }

    /**
     * Close ({@code soft} false: an open or soft-closed period) or soft-close ({@code soft} true: an open period only)
     * with its fixed due-total and each person's; false when it is not there or cannot be.
     */
    public boolean close(String sheetId, String name, BigDecimal total, Map<Long, BigDecimal> personTotals, boolean soft) {
        return close(sheetId, name, total, personTotals, Map.of(), soft);
    }

    /** As {@link #close(String, String, BigDecimal, Map, boolean)}, fixing each person's carried figure for it too. */
    public boolean close(String sheetId, String name, BigDecimal total, Map<Long, BigDecimal> personTotals,
            Map<Long, BigDecimal> personCarried, boolean soft) {
        String sql = soft
                ? "UPDATE period SET soft_closed = TRUE, closed_total = ? WHERE sheet_id = ? AND name = ? AND closed = FALSE AND soft_closed = FALSE"
                : "UPDATE period SET closed = TRUE, soft_closed = FALSE, closed_total = ? WHERE sheet_id = ? AND name = ? AND closed = FALSE";
        if (jdbc.update(sql, total, sheetId, name) != 1) {
            return false;
        }
        jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        for (Map.Entry<Long, BigDecimal> e : personTotals.entrySet()) {
            jdbc.update("INSERT INTO period_person_total (sheet_id, period_name, person_id, total) VALUES (?, ?, ?, ?)",
                    sheetId, name, e.getKey(), e.getValue());
        }
        jdbc.update("DELETE FROM period_person_carried WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        for (Map.Entry<Long, BigDecimal> e : personCarried.entrySet()) {
            jdbc.update("INSERT INTO period_person_carried (sheet_id, period_name, person_id, carried) VALUES (?, ?, ?, ?)",
                    sheetId, name, e.getKey(), e.getValue());
        }
        return true;
    }

    /**
     * Fix each pool member's cut for the period as it stands now, by pool name then member key (replacing any fixed
     * before).
     */
    public void fixPoolCuts(String sheetId, String name, Map<String, Map<String, BigDecimal>> cuts) {
        jdbc.update("DELETE FROM period_pool_cut WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        int position = 0;
        for (Map.Entry<String, Map<String, BigDecimal>> pool : cuts.entrySet()) {
            for (Map.Entry<String, BigDecimal> e : pool.getValue().entrySet()) {
                jdbc.update("INSERT INTO period_pool_cut (sheet_id, period_name, pool_name, member_key, position, cut)"
                        + " VALUES (?, ?, ?, ?, ?, ?)", sheetId, name, pool.getKey(), e.getKey(), position++, e.getValue());
            }
        }
    }

    /** Each fixed period's pool cuts: by period name, then pool name, then member key (empty while a period is open). */
    public Map<String, Map<String, Map<String, BigDecimal>>> poolCuts(String sheetId) {
        Map<String, Map<String, Map<String, BigDecimal>>> out = new LinkedHashMap<>();
        jdbc.query("SELECT period_name, pool_name, member_key, cut FROM period_pool_cut WHERE sheet_id = ? ORDER BY position",
                rs -> {
                    out.computeIfAbsent(rs.getString(1), k -> new LinkedHashMap<>())
                            .computeIfAbsent(rs.getString(2), k -> new LinkedHashMap<>())
                            .put(rs.getString(3), rs.getBigDecimal(4));
                }, sheetId);
        return out;
    }

    /** Reopen a closed or soft-closed period: its due-total is live again; false when it is not there or neither. */
    public boolean reopen(String sheetId, String name) {
        if (jdbc.update("UPDATE period SET closed = FALSE, soft_closed = FALSE, closed_total = NULL WHERE sheet_id = ? AND name = ?"
                + " AND (closed = TRUE OR soft_closed = TRUE) AND locked = FALSE",
                sheetId, name) != 1) {
            return false;
        }
        jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        jdbc.update("DELETE FROM period_person_carried WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        jdbc.update("DELETE FROM period_pool_cut WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        return true;
    }

    /** Lock or unlock a period; false when it is not there or already so. */
    public boolean setLocked(String sheetId, String name, boolean locked) {
        return jdbc.update("UPDATE period SET locked = ? WHERE sheet_id = ? AND name = ? AND locked = ?",
                locked, sheetId, name, !locked) == 1;
    }

    /** Add {@code amount} to the person's opening balance for the period. */
    public void addOpening(String sheetId, String periodName, long personId, BigDecimal amount) {
        if (jdbc.update("UPDATE period_person_opening SET amount = amount + ? WHERE sheet_id = ? AND period_name = ? AND person_id = ?",
                amount, sheetId, periodName, personId) == 0) {
            jdbc.update("INSERT INTO period_person_opening (sheet_id, period_name, person_id, amount) VALUES (?, ?, ?, ?)",
                    sheetId, periodName, personId, amount);
        }
    }

    /** Each person's opening balance for each period on the sheet, by period name then person id. */
    public Map<String, Map<Long, BigDecimal>> openings(String sheetId) {
        Map<String, Map<Long, BigDecimal>> out = new LinkedHashMap<>();
        jdbc.query("SELECT period_name, person_id, amount FROM period_person_opening WHERE sheet_id = ? ORDER BY person_id",
                rs -> {
                    out.computeIfAbsent(rs.getString("period_name"), k -> new LinkedHashMap<>())
                            .put(rs.getLong("person_id"), rs.getBigDecimal("amount"));
                }, sheetId);
        return out;
    }

    /** Take {@code amount} back off the person's opening balance for the period; the row goes once it is zero. */
    public void takeBackOpening(String sheetId, String periodName, long personId, BigDecimal amount) {
        jdbc.update("UPDATE period_person_opening SET amount = amount - ? WHERE sheet_id = ? AND period_name = ? AND person_id = ?",
                amount, sheetId, periodName, personId);
        jdbc.update("DELETE FROM period_person_opening WHERE sheet_id = ? AND period_name = ? AND person_id = ? AND amount = 0",
                sheetId, periodName, personId);
    }

    /** Remove a period from the sheet, with its fixed figures and openings. */
    public void delete(String sheetId, String name) {
        jdbc.update("DELETE FROM period WHERE sheet_id = ? AND name = ?", sheetId, name);
    }
}
