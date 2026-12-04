package net.officefloor.hq.app.period;

import java.sql.Date;
import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The stored periods: per sheet, names unique, no two overlapping; listed by from-date. */
@Service
public class PeriodStore {

    private final JdbcTemplate jdbc;
    private final SheetStore sheets;

    public PeriodStore(JdbcTemplate jdbc, SheetStore sheets) {
        this.jdbc = jdbc;
        this.sheets = sheets;
    }

    public List<Period> list(String sheetId) {
        List<Period> periods = jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? ORDER BY from_date",
                PeriodStore::row, sheetId);
        java.util.Map<String, java.util.Map<Long, String>> fixed = new java.util.HashMap<>();
        java.util.Map<String, java.util.Map<Long, String>> carried = new java.util.HashMap<>();
        jdbc.query("SELECT period_name, person_id, total, carried FROM period_person_total WHERE sheet_id = ?", rs -> {
            fixed.computeIfAbsent(rs.getString(1), k -> new java.util.TreeMap<>()).put(rs.getLong(2),
                    rs.getBigDecimal(3).setScale(2).toPlainString());
            java.math.BigDecimal c = rs.getBigDecimal(4);
            if (c != null) {
                carried.computeIfAbsent(rs.getString(1), k -> new java.util.TreeMap<>()).put(rs.getLong(2),
                        c.setScale(2).toPlainString());
            }
        }, sheetId);
        java.util.Map<String, java.util.Map<Long, String>> openings = openings(sheetId);
        return periods.stream().map(p -> p.closed() && fixed.containsKey(p.name())
                ? new Period(p.name(), p.from(), p.to(), true, p.closedTotal(), fixed.get(p.name()), p.soft(), p.cap(),
                        carried.get(p.name()), openings.getOrDefault(p.name(), java.util.Map.of()), p.locked())
                : new Period(p.name(), p.from(), p.to(), p.closed(), p.closedTotal(), p.personTotals(), p.soft(), p.cap(),
                        p.personCarried(), openings.getOrDefault(p.name(), java.util.Map.of()), p.locked())).toList();
    }

    /** Each period's opening figures by person id (two decimals), by period name. */
    public java.util.Map<String, java.util.Map<Long, String>> openings(String sheetId) {
        java.util.Map<String, java.util.Map<Long, String>> openings = new java.util.HashMap<>();
        jdbc.query("SELECT period_name, person_id, amount FROM opening_balance WHERE sheet_id = ?", rs -> {
            openings.computeIfAbsent(rs.getString(1), k -> new java.util.TreeMap<>()).put(rs.getLong(2),
                    rs.getBigDecimal(3).setScale(2).toPlainString());
        }, sheetId);
        return openings;
    }

    /** Add an amount to a person's opening figure for a period. */
    public boolean addOpening(String sheetId, String period, long personId, java.math.BigDecimal amount) {
        int n = jdbc.update("UPDATE opening_balance SET amount = amount + ? WHERE sheet_id = ? AND period_name = ?"
                + " AND person_id = ?", amount, sheetId, period, personId);
        if (n == 0) {
            jdbc.update("INSERT INTO opening_balance (sheet_id, period_name, person_id, amount) VALUES (?, ?, ?, ?)",
                    sheetId, period, personId, amount);
            return true;
        }
        return false;
    }

    /** The last rollover made on a sheet, kept so it can be undone; null when none (or it was undone). */
    public record LastRollover(String by, java.time.LocalDate on, int fy, List<String> periods,
            List<RolloverOpening> openings) {
    }

    /** An opening amount a rollover added: created when the opening row did not exist before. */
    public record RolloverOpening(String period, long personId, java.math.BigDecimal amount, boolean created) {
    }

    /** Remember a rollover as the sheet's last, replacing any earlier one. */
    public void rememberRollover(String sheetId, LastRollover last) {
        forgetRollover(sheetId);
        jdbc.update("INSERT INTO last_rollover (sheet_id, made_by, made_on, fy) VALUES (?, ?, ?, ?)", sheetId,
                last.by(), Date.valueOf(last.on()), last.fy());
        for (String name : last.periods()) {
            jdbc.update("INSERT INTO last_rollover_period (sheet_id, period_name) VALUES (?, ?)", sheetId, name);
        }
        for (RolloverOpening o : last.openings()) {
            jdbc.update("INSERT INTO last_rollover_opening (sheet_id, period_name, person_id, amount, created) "
                    + "VALUES (?, ?, ?, ?, ?)", sheetId, o.period(), o.personId(), o.amount(), o.created());
        }
    }

    /** The sheet's last rollover, or null. */
    public LastRollover lastRollover(String sheetId) {
        List<LastRollover> found = jdbc.query("SELECT made_by, made_on, fy FROM last_rollover WHERE sheet_id = ?",
                (rs, i) -> new LastRollover(rs.getString(1), rs.getDate(2).toLocalDate(), rs.getInt(3), List.of(),
                        List.of()), sheetId);
        if (found.isEmpty()) {
            return null;
        }
        LastRollover head = found.get(0);
        List<String> periods = jdbc.queryForList(
                "SELECT period_name FROM last_rollover_period WHERE sheet_id = ? ORDER BY period_name", String.class,
                sheetId);
        List<RolloverOpening> openings = jdbc.query("SELECT period_name, person_id, amount, created "
                + "FROM last_rollover_opening WHERE sheet_id = ?",
                (rs, i) -> new RolloverOpening(rs.getString(1), rs.getLong(2), rs.getBigDecimal(3), rs.getBoolean(4)),
                sheetId);
        return new LastRollover(head.by(), head.on(), head.fy(), periods, openings);
    }

    /** Forget the sheet's last rollover. */
    public void forgetRollover(String sheetId) {
        jdbc.update("DELETE FROM last_rollover_opening WHERE sheet_id = ?", sheetId);
        jdbc.update("DELETE FROM last_rollover_period WHERE sheet_id = ?", sheetId);
        jdbc.update("DELETE FROM last_rollover WHERE sheet_id = ?", sheetId);
    }

    /** Take back an opening amount a rollover added (removing the row when the rollover created it). */
    public void takeBackOpening(String sheetId, RolloverOpening o) {
        if (o.created()) {
            jdbc.update("DELETE FROM opening_balance WHERE sheet_id = ? AND period_name = ? AND person_id = ?",
                    sheetId, o.period(), o.personId());
        } else {
            jdbc.update("UPDATE opening_balance SET amount = amount - ? WHERE sheet_id = ? AND period_name = ?"
                    + " AND person_id = ?", o.amount(), sheetId, o.period(), o.personId());
        }
    }

    /** Remove a period and what is kept against it. */
    public void remove(String sheetId, String name) {
        jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        jdbc.update("DELETE FROM period_pool_snapshot WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        jdbc.update("DELETE FROM opening_balance WHERE sheet_id = ? AND period_name = ?", sheetId, name);
        jdbc.update("DELETE FROM period WHERE sheet_id = ? AND name = ?", sheetId, name);
    }

    private static final String COLUMNS = "name, from_date, to_date, closed, closed_total, soft, cap, locked";

    private static Period row(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        java.math.BigDecimal total = rs.getBigDecimal(5);
        return new Period(rs.getString(1), rs.getDate(2).toLocalDate().toString(),
                rs.getDate(3).toLocalDate().toString(), rs.getBoolean(4),
                total == null ? null : total.setScale(2).toPlainString(), java.util.Map.of(), rs.getBoolean(6),
                rs.getObject(7) == null ? null : rs.getInt(7), null, java.util.Map.of(), rs.getBoolean(8));
    }

    /** The period, locked for closing; refused when there is no such period or it is already closed. */
    public Period lockForClose(String sheetId, String name) throws InvalidSheetRequestException {
        return lockForClose(sheetId, name, false);
    }

    /**
     * The period, locked for closing (soft: soft-closing); refused when there is no such period, or it is
     * already closed — except that a soft-closed period may be closed outright.
     */
    public Period lockForClose(String sheetId, String name, boolean soft) throws InvalidSheetRequestException {
        List<Period> found = jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND name = ? FOR UPDATE",
                PeriodStore::row, sheetId, name);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException("No such period on this sheet.");
        }
        Period p = found.get(0);
        if (p.closed() && (soft || !p.soft())) {
            throw new InvalidSheetRequestException("Period " + name + " is already " + (p.soft() ? "soft-closed." : "closed."));
        }
        return found.get(0);
    }

    /** Mark a period closed with its due-total and each person's due-total and carried figure for it fixed. */
    public Period close(String sheetId, Period period, java.math.BigDecimal total,
            java.util.Map<Long, java.math.BigDecimal> personTotals,
            java.util.Map<Long, java.math.BigDecimal> personCarried, boolean soft) {
        jdbc.update("UPDATE period SET closed = TRUE, soft = ?, closed_total = ? WHERE sheet_id = ? AND name = ?",
                soft, total, sheetId, period.name());
        jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND period_name = ?", sheetId, period.name());
        java.util.Map<Long, String> shown = new java.util.TreeMap<>();
        java.util.Map<Long, String> carried = new java.util.TreeMap<>();
        java.util.Set<Long> ids = new java.util.TreeSet<>(personTotals.keySet());
        ids.addAll(personCarried.keySet());
        for (Long id : ids) {
            java.math.BigDecimal t = personTotals.getOrDefault(id, java.math.BigDecimal.ZERO).setScale(2);
            java.math.BigDecimal c = personCarried.getOrDefault(id, java.math.BigDecimal.ZERO).setScale(2);
            jdbc.update("INSERT INTO period_person_total (sheet_id, period_name, person_id, total, carried) "
                    + "VALUES (?, ?, ?, ?, ?)", sheetId, period.name(), id, t, c);
            shown.put(id, t.toPlainString());
            carried.put(id, c.toPlainString());
        }
        return new Period(period.name(), period.from(), period.to(), true, total.setScale(2).toPlainString(), shown, soft,
                period.cap(), carried, openings(sheetId).getOrDefault(period.name(), java.util.Map.of()), period.locked());
    }

    /** The period, locked for reopening; refused when there is no such period or it is not closed. */
    public Period lockForReopen(String sheetId, String name) throws InvalidSheetRequestException {
        List<Period> found = jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND name = ? FOR UPDATE",
                PeriodStore::row, sheetId, name);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException("No such period on this sheet.");
        }
        if (!found.get(0).closed()) {
            throw new InvalidSheetRequestException("Period " + name + " is not closed.");
        }
        if (found.get(0).locked()) {
            throw new InvalidSheetRequestException("Period " + name + " is locked: unlock it before reopening.");
        }
        return found.get(0);
    }

    /**
     * The period, locked for locking (locking: true) or unlocking (false); refused when there is no such
     * period, or it is already locked (or, unlocking, not locked).
     */
    public Period lockForLocking(String sheetId, String name, boolean locking) throws InvalidSheetRequestException {
        List<Period> found = jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND name = ? FOR UPDATE",
                PeriodStore::row, sheetId, name);
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException("No such period on this sheet.");
        }
        Period p = found.get(0);
        if (p.locked() == locking) {
            throw new InvalidSheetRequestException("Period " + name + (locking ? " is already locked." : " is not locked."));
        }
        return p;
    }

    /** Set a period's locked flag; answers it as the screen sees it. */
    public Period setLocked(String sheetId, Period period, boolean locked) {
        jdbc.update("UPDATE period SET locked = ? WHERE sheet_id = ? AND name = ?", locked, sheetId, period.name());
        return list(sheetId).stream().filter(p -> p.name().equals(period.name())).findFirst()
                .orElse(period.withLocked(locked));
    }

    /** Mark a period open again: its due-total and its pool members' cuts are live once more. */
    public Period reopen(String sheetId, Period period) {
        jdbc.update("UPDATE period SET closed = FALSE, soft = FALSE, closed_total = NULL WHERE sheet_id = ? AND name = ?", sheetId,
                period.name());
        jdbc.update("DELETE FROM period_person_total WHERE sheet_id = ? AND period_name = ?", sheetId, period.name());
        // the pools fixed at its close go: its cuts are live again
        jdbc.update("DELETE FROM period_pool_snapshot WHERE sheet_id = ? AND period_name = ?", sheetId, period.name());
        return new Period(period.name(), period.from(), period.to(), false, null, java.util.Map.of(), false, period.cap(),
                null, openings(sheetId).getOrDefault(period.name(), java.util.Map.of()), false);
    }

    /**
     * Refuse a change to a claim due by the given date when that date lies inside a closed period (a
     * soft-closed one allows it)
     * (the period row is locked so a close at the same moment waits for the change, or the change for it).
     */
    public void refuseIfClosed(String sheetId, java.time.LocalDate date) throws InvalidSheetRequestException {
        List<Period> found = jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND from_date <= ? "
                + "AND to_date >= ? FOR UPDATE", PeriodStore::row, sheetId, Date.valueOf(date), Date.valueOf(date));
        for (Period p : found) {
            if (p.closed() && !p.soft()) {
                throw new InvalidSheetRequestException("Period " + p.name() + " is closed: claims due in it cannot change.");
            }
        }
    }

    /**
     * Refuse opening a claim of the person due by the given date when that date lies in a period with a cap
     * and the person already has that many OPEN or PENDING claims due in it (the period row is locked so
     * two opens at once wait for each other).
     */
    public void refuseIfCapped(String sheetId, long personId, java.time.LocalDate dueBy) throws InvalidSheetRequestException {
        List<Period> found = jdbc.query("SELECT " + COLUMNS + " FROM period WHERE sheet_id = ? AND from_date <= ? "
                + "AND to_date >= ? FOR UPDATE", PeriodStore::row, sheetId, Date.valueOf(dueBy), Date.valueOf(dueBy));
        for (Period p : found) {
            if (p.cap() == null) {
                continue;
            }
            Integer open = jdbc.queryForObject("SELECT COUNT(*) FROM claim WHERE sheet_id = ? AND person_id = ? "
                    + "AND status IN ('OPEN', 'PENDING') AND due_by >= ? AND due_by <= ?", Integer.class, sheetId,
                    personId, Date.valueOf(java.time.LocalDate.parse(p.from())), Date.valueOf(java.time.LocalDate.parse(p.to())));
            if (open != null && open >= p.cap()) {
                throw new InvalidSheetRequestException("Period " + p.name() + " allows at most " + p.cap()
                        + " open claims per person.");
            }
        }
    }

    /** Add a period; refused (nothing written) when its name is taken or its dates overlap another's. */
    public Period add(String sheetId, PeriodFields fields) throws InvalidSheetRequestException {
        lockSheet(sheetId);
        String clash = clashes(sheetId, fields);
        if (clash != null) {
            throw new InvalidSheetRequestException(clash);
        }
        return insert(sheetId, fields);
    }

    /** Lock the sheet's row (creating it if new) so periods added at once wait for each other. */
    public void lockSheet(String sheetId) {
        sheets.today(sheetId);
        jdbc.query("SELECT id FROM sheet WHERE id = ? FOR UPDATE", (rs, i) -> rs.getString(1), sheetId);
    }

    /** Why the period cannot be added (its name is taken or its dates overlap another's); null when it can. */
    public String clashes(String sheetId, PeriodFields fields) {
        Integer named = jdbc.queryForObject("SELECT COUNT(*) FROM period WHERE sheet_id = ? AND name = ?",
                Integer.class, sheetId, fields.name());
        if (named != null && named > 0) {
            return "A period named " + fields.name() + " already exists.";
        }
        List<String> overlaps = jdbc.query("SELECT name FROM period WHERE sheet_id = ? AND from_date <= ? "
                + "AND to_date >= ? ORDER BY from_date", (rs, i) -> rs.getString(1), sheetId,
                Date.valueOf(fields.to()), Date.valueOf(fields.from()));
        if (!overlaps.isEmpty()) {
            return "The dates overlap period " + overlaps.get(0) + ".";
        }
        return null;
    }

    /** Write a period already checked against the others. */
    public Period insert(String sheetId, PeriodFields fields) {
        jdbc.update("INSERT INTO period (sheet_id, name, from_date, to_date, cap) VALUES (?, ?, ?, ?, ?)", sheetId,
                fields.name(), Date.valueOf(fields.from()), Date.valueOf(fields.to()), fields.cap());
        return new Period(fields.name(), fields.from().toString(), fields.to().toString(), false, null, java.util.Map.of(), false,
                fields.cap(), null, java.util.Map.of(), false);
    }

    /** Remove every period (test reset). */
    public void clear() {
        jdbc.update("DELETE FROM period_person_total");
        jdbc.update("DELETE FROM period_pool_snapshot");
        jdbc.update("DELETE FROM last_rollover_opening");
        jdbc.update("DELETE FROM last_rollover_period");
        jdbc.update("DELETE FROM last_rollover");
        jdbc.update("DELETE FROM period");
    }
}
