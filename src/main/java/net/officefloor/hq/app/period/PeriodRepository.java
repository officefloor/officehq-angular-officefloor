package net.officefloor.hq.app.period;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Stores each sheet's periods. */
@Repository
public class PeriodRepository {

    private final JdbcTemplate jdbc;

    public PeriodRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's periods, by from-date. */
    public List<Period> list(String sheetId) {
        Map<Long, Map<Long, Long>> personTotals = new HashMap<>();
        Map<Long, Map<Long, Long>> personCarried = new HashMap<>();
        jdbc.query("SELECT t.period_id, t.person_id, t.total_cents, t.carried_cents FROM period_person_total t"
                + " JOIN period p ON p.id = t.period_id WHERE p.sheet_id = ?",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                    personTotals.computeIfAbsent(rs.getLong(1), k -> new HashMap<>()).put(rs.getLong(2), rs.getLong(3));
                    personCarried.computeIfAbsent(rs.getLong(1), k -> new HashMap<>()).put(rs.getLong(2), rs.getLong(4));
                },
                sheetId);
        return jdbc.query("SELECT id, sheet_id, name, from_date, to_date, closed, closed_total, soft, claim_cap, locked, frozen_pools FROM period"
                + " WHERE sheet_id = ? ORDER BY from_date, id",
                (rs, i) -> new Period(rs.getLong("id"), rs.getString("sheet_id"), rs.getString("name"),
                        rs.getDate("from_date").toLocalDate(), rs.getDate("to_date").toLocalDate(),
                        rs.getBoolean("closed"), (Long) rs.getObject("closed_total", Long.class),
                        Map.copyOf(personTotals.getOrDefault(rs.getLong("id"), Map.of())), rs.getBoolean("soft"),
                        (Integer) rs.getObject("claim_cap", Integer.class),
                        Map.copyOf(personCarried.getOrDefault(rs.getLong("id"), Map.of())), rs.getBoolean("locked"),
                        net.officefloor.hq.app.pool.FrozenPools.fromBytes(rs.getBytes("frozen_pools"))),
                sheetId);
    }

    /** The period on the sheet with the id; null when none. */
    public Period find(String sheetId, long id) {
        return list(sheetId).stream().filter(p -> p.id() == id).findFirst().orElse(null);
    }

    /** The (fully, not soft-) closed period on the sheet containing the date; null when none does. */
    public Period closedContaining(String sheetId, java.time.LocalDate date) {
        return list(sheetId).stream().filter(p -> p.hardClosed() && p.contains(date)).findFirst().orElse(null);
    }

    /**
     * Closes the period, fixing each person's due-total and carried figure for it (in cents, by person id), its
     * own due-total as their sum, and the pools as they stand now (each member's cut).
     */
    public void close(long id, Map<Long, Long> personTotals, Map<Long, Long> personCarried,
            net.officefloor.hq.app.pool.FrozenPools pools) {
        fix(id, personTotals, personCarried, false, pools);
    }

    /**
     * Soft-closes the period, fixing each person's due-total and carried figure for it and its own due-total as
     * their sum; claims stay changeable.
     */
    public void softClose(long id, Map<Long, Long> personTotals, Map<Long, Long> personCarried,
            net.officefloor.hq.app.pool.FrozenPools pools) {
        fix(id, personTotals, personCarried, true, pools);
    }

    private void fix(long id, Map<Long, Long> personTotals, Map<Long, Long> personCarried, boolean soft,
            net.officefloor.hq.app.pool.FrozenPools pools) {
        long total = personTotals.values().stream().mapToLong(Long::longValue).sum();
        jdbc.update("UPDATE period SET closed = TRUE, soft = ?, closed_total = ?, frozen_pools = ? WHERE id = ?", soft,
                total, pools == null ? null : pools.toBytes(), id);
        jdbc.update("DELETE FROM period_person_total WHERE period_id = ?", id);
        java.util.Set<Long> ids = new java.util.LinkedHashSet<>(personTotals.keySet());
        ids.addAll(personCarried.keySet());
        for (Long person : ids) {
            jdbc.update("INSERT INTO period_person_total (period_id, person_id, total_cents, carried_cents)"
                    + " VALUES (?, ?, ?, ?)", id, person, personTotals.getOrDefault(person, 0L),
                    personCarried.getOrDefault(person, 0L));
        }
    }

    /** Reopens the period: no longer closed, its due-total, everyone's carried figure and pool cuts live again. */
    public void reopen(long id) {
        jdbc.update("UPDATE period SET closed = FALSE, soft = FALSE, closed_total = NULL, frozen_pools = NULL WHERE id = ?", id);
        jdbc.update("DELETE FROM period_person_total WHERE period_id = ?", id);
    }

    /** Locks or unlocks the period. */
    public void setLocked(long id, boolean locked) {
        jdbc.update("UPDATE period SET locked = ? WHERE id = ?", locked, id);
    }

    /** Locks the sheet's row so periods are added to it one at a time. */
    public void lockSheet(String sheetId) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", sheetId);
    }

    /** Adds a period to the sheet. */
    public Period add(String sheetId, ValidPeriod p) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO period (sheet_id, name, from_date, to_date, claim_cap) VALUES (?, ?, ?, ?, ?)",
                    new String[] { "id" });
            ps.setString(1, sheetId);
            ps.setString(2, p.name());
            ps.setDate(3, Date.valueOf(p.from()));
            ps.setDate(4, Date.valueOf(p.to()));
            ps.setObject(5, p.cap());
            return ps;
        }, keys);
        return new Period(keys.getKey().longValue(), sheetId, p.name(), p.from(), p.to(), p.cap());
    }
}
