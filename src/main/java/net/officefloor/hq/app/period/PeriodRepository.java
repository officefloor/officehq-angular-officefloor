package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Data access for the periods of a sheet. */
@Repository
public class PeriodRepository {

    private static final RowMapper<Period> ROW = (rs, n) -> new Period(rs.getLong("id"), rs.getString("sheet_id"),
            rs.getString("name"), rs.getObject("from_date", LocalDate.class), rs.getObject("to_date", LocalDate.class),
            rs.getBoolean("closed"), rs.getBigDecimal("closed_total"), java.util.Map.of(), rs.getBoolean("soft"),
            (Integer) rs.getObject("claim_cap"));

    private static final String COLUMNS = "id, sheet_id, name, from_date, to_date, closed, closed_total, soft, claim_cap";

    private final JdbcTemplate jdbc;

    public PeriodRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Whether the sheet has been loaded (and so exists); locks it so adds are checked one at a time. */
    public boolean lockSheet(String sheetId) {
        return !jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", (rs, n) -> rs.getString(1), sheetId)
                .isEmpty();
    }

    /** The periods on the sheet, by from-date. */
    public List<Period> list(String sheetId) {
        List<Period> periods = jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ?"
                + " ORDER BY from_date, id", ROW, sheetId);
        java.util.Map<Long, java.util.Map<Long, BigDecimal>> totals = new java.util.HashMap<>();
        jdbc.query("SELECT t.period_id, t.person_id, t.total FROM period_person_total t"
                + " JOIN period p ON p.id = t.period_id WHERE p.sheet_id = ?", rs -> {
                    totals.computeIfAbsent(rs.getLong(1), k -> new java.util.HashMap<>()).put(rs.getLong(2),
                            rs.getBigDecimal(3));
                }, sheetId);
        java.util.Map<Long, java.util.Map<Long, BigDecimal>> carried = carriedOf(sheetId);
        return periods.stream().map(p -> p.withPersonTotals(totals.getOrDefault(p.id(), java.util.Map.of()))
                .withPersonCarried(carried.getOrDefault(p.id(), java.util.Map.of()))).toList();
    }

    /** Each period's opening balances on the sheet, by period id then person id. */
    public java.util.Map<Long, java.util.Map<Long, BigDecimal>> openingsOf(String sheetId) {
        java.util.Map<Long, java.util.Map<Long, BigDecimal>> openings = new java.util.HashMap<>();
        jdbc.query("SELECT t.period_id, t.person_id, t.amount FROM period_person_opening t"
                + " JOIN period p ON p.id = t.period_id WHERE p.sheet_id = ?", rs -> {
                    openings.computeIfAbsent(rs.getLong(1), k -> new java.util.HashMap<>()).put(rs.getLong(2),
                            rs.getBigDecimal(3));
                }, sheetId);
        return openings;
    }

    /** Adds the amount to the person's opening balance for the period. */
    public void addOpening(long periodId, long personId, BigDecimal amount) {
        if (jdbc.update("UPDATE period_person_opening SET amount = amount + ? WHERE period_id = ? AND person_id = ?",
                amount, periodId, personId) == 0) {
            jdbc.update("INSERT INTO period_person_opening (period_id, person_id, amount) VALUES (?, ?, ?)",
                    periodId, personId, amount);
        }
    }

    /** Each period's fixed carried figures on the sheet, by period id then person id. */
    private java.util.Map<Long, java.util.Map<Long, BigDecimal>> carriedOf(String sheetId) {
        java.util.Map<Long, java.util.Map<Long, BigDecimal>> carried = new java.util.HashMap<>();
        jdbc.query("SELECT t.period_id, t.person_id, t.carried FROM period_person_carried t"
                + " JOIN period p ON p.id = t.period_id WHERE p.sheet_id = ?", rs -> {
                    carried.computeIfAbsent(rs.getLong(1), k -> new java.util.HashMap<>()).put(rs.getLong(2),
                            rs.getBigDecimal(3));
                }, sheetId);
        return carried;
    }

    /** Fixes each person's due-total and carried figure for the period (just closed). */
    public void fixPersonTotals(Period period, java.util.Map<Long, BigDecimal> totals,
            java.util.Map<Long, BigDecimal> carried) {
        jdbc.update("DELETE FROM period_person_total WHERE period_id = ?", period.id());
        for (var e : totals.entrySet()) {
            jdbc.update("INSERT INTO period_person_total (period_id, person_id, total) VALUES (?, ?, ?)", period.id(),
                    e.getKey(), e.getValue());
        }
        jdbc.update("DELETE FROM period_person_carried WHERE period_id = ?", period.id());
        for (var e : carried.entrySet()) {
            jdbc.update("INSERT INTO period_person_carried (period_id, person_id, carried) VALUES (?, ?, ?)",
                    period.id(), e.getKey(), e.getValue());
        }
        logState(period.sheetId(), period.id());
    }

    /** Figures by person id from "<person id>=<figure>" pairs separated by commas. */
    private static java.util.Map<Long, BigDecimal> parseFigures(String text) {
        java.util.Map<Long, BigDecimal> figures = new java.util.HashMap<>();
        if (text != null && !text.isEmpty()) {
            for (String pair : text.split(",")) {
                String[] kv = pair.split("=");
                figures.put(Long.parseLong(kv[0]), new BigDecimal(kv[1]));
            }
        }
        return figures;
    }

    /** Keeps the period's closed state as it stands now in its history, as made on the sheet's today. */
    private void logState(String sheetId, long periodId) {
        StringBuilder totals = new StringBuilder();
        jdbc.query("SELECT person_id, total FROM period_person_total WHERE period_id = ? ORDER BY person_id", rs -> {
            if (totals.length() > 0) totals.append(',');
            totals.append(rs.getLong(1)).append('=').append(rs.getBigDecimal(2).toPlainString());
        }, periodId);
        StringBuilder carried = new StringBuilder();
        jdbc.query("SELECT person_id, carried FROM period_person_carried WHERE period_id = ? ORDER BY person_id", rs -> {
            if (carried.length() > 0) carried.append(',');
            carried.append(rs.getLong(1)).append('=').append(rs.getBigDecimal(2).toPlainString());
        }, periodId);
        jdbc.update("INSERT INTO period_log (sheet_id, period_id, closed, soft, closed_total, person_totals, person_carried, made_on)"
                + " SELECT p.sheet_id, p.id, p.closed, p.soft, p.closed_total, ?, ?, s.today FROM period p"
                + " JOIN sheet s ON s.id = p.sheet_id WHERE p.sheet_id = ? AND p.id = ?", totals.toString(),
                carried.toString(), sheetId, periodId);
    }

    /**
     * The periods on the sheet as they stood at the end of the last change made while the sheet's today
     * was on or before the date, by from-date: those added by then, each closed or open as it was then.
     */
    public List<Period> listAsOf(String sheetId, LocalDate date) {
        java.util.Map<Long, Period> latest = new java.util.HashMap<>();
        jdbc.query("SELECT period_id, closed, soft, closed_total, person_totals, person_carried FROM period_log"
                + " WHERE sheet_id = ? AND made_on <= ? ORDER BY id", rs -> {
                    latest.put(rs.getLong("period_id"), new Period(rs.getLong("period_id"), sheetId, null, null, null,
                            rs.getBoolean("closed"), rs.getBigDecimal("closed_total"),
                            parseFigures(rs.getString("person_totals")), rs.getBoolean("soft"), null,
                            parseFigures(rs.getString("person_carried"))));
                }, sheetId, java.sql.Date.valueOf(date));
        java.util.Set<Long> logged = new java.util.HashSet<>(jdbc.queryForList(
                "SELECT DISTINCT period_id FROM period_log WHERE sheet_id = ?", Long.class, sheetId));
        List<Period> periods = jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND added_on <= ?"
                + " ORDER BY from_date, id", ROW, sheetId, java.sql.Date.valueOf(date));
        java.util.Map<Long, java.util.Map<Long, BigDecimal>> now = new java.util.HashMap<>();
        jdbc.query("SELECT t.period_id, t.person_id, t.total FROM period_person_total t"
                + " JOIN period p ON p.id = t.period_id WHERE p.sheet_id = ?", rs -> {
                    now.computeIfAbsent(rs.getLong(1), k -> new java.util.HashMap<>()).put(rs.getLong(2), rs.getBigDecimal(3));
                }, sheetId);
        java.util.Map<Long, java.util.Map<Long, BigDecimal>> carriedNow = carriedOf(sheetId);
        List<Period> out = new java.util.ArrayList<>();
        for (Period p : periods) {
            Period then = latest.get(p.id());
            if (then != null) {
                out.add(new Period(p.id(), sheetId, p.name(), p.from(), p.to(), then.closed(), then.closedTotal(),
                        then.closed() ? then.personTotals() : java.util.Map.of(), then.soft(), p.cap(),
                        then.closed() ? then.personCarried() : java.util.Map.of()));
            } else if (logged.contains(p.id())) {
                // closed only after the date: open then
                out.add(new Period(p.id(), sheetId, p.name(), p.from(), p.to(), false, null, java.util.Map.of(), false, p.cap()));
            } else {
                // never closed since the history began: as it is now
                out.add(p.withPersonTotals(now.getOrDefault(p.id(), java.util.Map.of()))
                        .withPersonCarried(carriedNow.getOrDefault(p.id(), java.util.Map.of())));
            }
        }
        return out;
    }

    /** Whether a period of the name (ignoring case) is on the sheet. */
    public boolean nameTaken(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND name_key = LOWER(?)",
                Integer.class, sheetId, name);
        return n != null && n > 0;
    }

    /** Whether a period on the sheet shares a day with the dates (inclusive). */
    public boolean overlaps(String sheetId, LocalDate from, LocalDate to) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND from_date <= ? AND to_date >= ?",
                Integer.class, sheetId, to, from);
        return n != null && n > 0;
    }

    public Period add(String sheetId, String name, LocalDate from, LocalDate to, String by) {
        return add(sheetId, name, from, to, by, null);
    }

    /** Adds the period with its cap on the open claims per person (null for none). */
    public Period add(String sheetId, String name, LocalDate from, LocalDate to, String by, Integer cap) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO period (sheet_id, name, from_date, to_date, added_by, added_on, claim_cap)"
                            + " VALUES (?, ?, ?, ?, ?, (SELECT today FROM sheet WHERE id = ?), ?)",
                    new String[] { "id" });
            ps.setString(1, sheetId);
            ps.setString(2, name);
            ps.setObject(3, from);
            ps.setObject(4, to);
            ps.setString(5, by);
            ps.setString(6, sheetId);
            if (cap == null) ps.setNull(7, java.sql.Types.INTEGER);
            else ps.setInt(7, cap);
            return ps;
        }, keys);
        return new Period(keys.getKey().longValue(), sheetId, name, from, to, false, null, java.util.Map.of(), false, cap);
    }

    /** The period on the sheet with the id. */
    public Optional<Period> find(String sheetId, long id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND id = ?", ROW, sheetId, id)
                .stream().findFirst();
    }

    /** The (fully, not soft) closed period on the sheet whose dates contain the date, if any. */
    public Optional<Period> closedOn(String sheetId, LocalDate date) {
        return jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND closed AND NOT soft"
                + " AND from_date <= ? AND to_date >= ?", ROW, sheetId, date, date).stream().findFirst();
    }

    /**
     * Closes (or soft-closes) the period with its due-total fixed; false when it was already closed
     * (a soft-closed period can still be closed, fixing its figures afresh, but not soft-closed again).
     */
    public boolean close(Period period, BigDecimal total, String by, boolean soft) {
        return jdbc.update("UPDATE period SET closed = TRUE, soft = ?, closed_total = ?, closed_by = ?"
                + " WHERE sheet_id = ? AND id = ? AND (NOT closed OR (soft AND NOT ?))", soft, total, by,
                period.sheetId(), period.id(), soft) == 1;
    }

    /** Reopens the closed period, dropping its fixed due-total; false when it was not closed. */
    public boolean reopen(Period period, String by) {
        jdbc.update("DELETE FROM period_person_total WHERE period_id = ?", period.id());
        jdbc.update("DELETE FROM period_person_carried WHERE period_id = ?", period.id());
        boolean reopened = jdbc.update("UPDATE period SET closed = FALSE, soft = FALSE, closed_total = NULL, closed_by = NULL, reopened_by = ?"
                + " WHERE sheet_id = ? AND id = ? AND closed", by, period.sheetId(), period.id()) == 1;
        if (reopened) logState(period.sheetId(), period.id());
        return reopened;
    }

    /**
     * How many claims belong to each period on the sheet (those whose due-by falls inside it), VOID and
     * DELETED claims left out, by period id (a period with none is absent).
     */
    public java.util.Map<Long, Integer> claimCountsOf(String sheetId) {
        java.util.Map<Long, Integer> counts = new java.util.HashMap<>();
        jdbc.query("SELECT p.id, COUNT(c.id) FROM period p JOIN claim c ON c.sheet_id = p.sheet_id"
                + " AND c.due_by >= p.from_date AND c.due_by <= p.to_date"
                + " WHERE p.sheet_id = ? AND c.status NOT IN ('VOID', 'DELETED') GROUP BY p.id",
                rs -> { counts.put(rs.getLong(1), rs.getInt(2)); }, sheetId);
        return counts;
    }

    /** How many claims belong to the period (their due-by falls inside it), VOID and DELETED claims left out. */
    public int claimsCount(Period period) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND due_by >= ? AND due_by <= ?"
                + " AND status NOT IN ('VOID', 'DELETED')", Integer.class, period.sheetId(), period.from(), period.to());
        return n == null ? 0 : n;
    }

    /** The ids of the locked periods on the sheet. */
    public java.util.Set<Long> lockedIds(String sheetId) {
        return new java.util.HashSet<>(jdbc.queryForList("SELECT id FROM period WHERE sheet_id = ? AND locked",
                Long.class, sheetId));
    }

    /** Whether the period is locked. */
    public boolean isLocked(long periodId) {
        return Boolean.TRUE.equals(jdbc.query("SELECT locked FROM period WHERE id = ?", (rs, n) -> rs.getBoolean(1),
                periodId).stream().findFirst().orElse(false));
    }

    /** Locks or unlocks the period; false when it already was so. */
    public boolean setLocked(Period period, boolean locked) {
        return jdbc.update("UPDATE period SET locked = ? WHERE sheet_id = ? AND id = ? AND locked = ?", locked,
                period.sheetId(), period.id(), !locked) == 1;
    }
}
