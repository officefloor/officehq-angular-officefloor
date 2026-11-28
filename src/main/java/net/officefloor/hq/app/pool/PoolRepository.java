package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's pools and their members. */
@Repository
public class PoolRepository {

    private final JdbcTemplate jdbc;

    public PoolRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * The sheet's pools in the order added, each with its members in the order added, then each crew as a
     * pool (in the order added): its lead and members, in that order, at equal shares of 100.00 (each
     * rounded half to even, the remainder on the lead).
     */
    public List<PoolResponse> list(String sheetId) {
        Map<Long, String> names = new LinkedHashMap<>();
        jdbc.query("SELECT id, name FROM pool WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    names.put(rs.getLong(1), rs.getString(2));
                }, sheetId);
        Map<Long, List<PoolResponse.Member>> members = new LinkedHashMap<>();
        jdbc.query("SELECT pool_id, person_id, member_pool_id, share, from_date, to_date FROM pool_member WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    long person = rs.getLong(2);
                    Long personId = rs.wasNull() ? null : person;
                    long pool = rs.getLong(3);
                    Long poolId = rs.wasNull() ? null : pool;
                    members.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(new PoolResponse.Member(
                            personId, poolId, rs.getBigDecimal(4).setScale(2).toPlainString(), date(rs.getDate(5)),
                            date(rs.getDate(6))));
                }, sheetId);
        List<PoolResponse> out = new ArrayList<>();
        for (Map.Entry<Long, String> e : names.entrySet())
            out.add(new PoolResponse(e.getKey(), e.getValue(), List.copyOf(members.getOrDefault(e.getKey(), List.of()))));
        out.addAll(crews(sheetId));
        return out;
    }

    /**
     * Each crew on the sheet as a pool: the lead and the members still on the sheet at equal shares, the
     * remainder on the lead (on the first of them when the lead has left).
     */
    private List<PoolResponse> crews(String sheetId) {
        Map<Long, String> names = new LinkedHashMap<>();
        Map<Long, List<Long>> people = new LinkedHashMap<>();
        jdbc.query("SELECT id, name, lead_id FROM crew WHERE sheet_id = ? ORDER BY id", rs -> {
            names.put(rs.getLong(1), rs.getString(2));
            people.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(rs.getLong(3));
        }, sheetId);
        jdbc.query("SELECT crew_id, person_id FROM crew_member WHERE sheet_id = ? ORDER BY id", rs -> {
            List<Long> ids = people.get(rs.getLong(1));
            if (ids != null) ids.add(rs.getLong(2));
        }, sheetId);
        // Only the people still on the sheet (a lead or member transferred away no longer shares).
        java.util.Set<Long> onSheet = new java.util.HashSet<>(
                jdbc.queryForList("SELECT id FROM person WHERE sheet_id = ?", Long.class, sheetId));
        List<PoolResponse> out = new ArrayList<>();
        for (Map.Entry<Long, String> e : names.entrySet()) {
            List<Long> ids = new ArrayList<>(people.get(e.getKey()));
            ids.removeIf(pid -> !onSheet.contains(pid));
            if (ids.isEmpty()) {
                out.add(new PoolResponse(-e.getKey(), e.getValue(), List.of(), true));
                continue;
            }
            BigDecimal each = HUNDRED.divide(BigDecimal.valueOf(ids.size()), 2, RoundingMode.HALF_EVEN);
            BigDecimal lead = HUNDRED.subtract(each.multiply(BigDecimal.valueOf(ids.size() - 1L)));
            List<PoolResponse.Member> members = new ArrayList<>();
            for (int i = 0; i < ids.size(); i++)
                members.add(new PoolResponse.Member(ids.get(i), null, (i == 0 ? lead : each).toPlainString(), null, null));
            out.add(new PoolResponse(-e.getKey(), e.getValue(), List.copyOf(members), true));
        }
        return out;
    }

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    /** Whether there is a crew with this name on the sheet (a crew is also a pool under its name). */
    public boolean hasCrew(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew WHERE sheet_id = ? AND name = ?", Integer.class,
                sheetId, name);
        return n != null && n > 0;
    }

    private static String date(java.sql.Date d) {
        return d == null ? null : d.toLocalDate().toString();
    }

    public boolean has(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool WHERE sheet_id = ? AND name = ?", Integer.class,
                sheetId, name);
        return n != null && n > 0;
    }

    /** The name of the pool with this id on the sheet, or null when there is none. */
    public String name(String sheetId, long poolId) {
        List<String> found = jdbc.queryForList("SELECT name FROM pool WHERE sheet_id = ? AND id = ?", String.class,
                sheetId, poolId);
        return found.isEmpty() ? null : found.get(0);
    }

    public void add(String sheetId, String name) {
        jdbc.update("INSERT INTO pool (sheet_id, name) VALUES (?, ?)", sheetId, name);
    }

    public boolean isMember(String sheetId, long poolId, long personId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM pool_member WHERE sheet_id = ? AND pool_id = ? AND person_id = ?", Integer.class,
                sheetId, poolId, personId);
        return n != null && n > 0;
    }

    public void addMember(String sheetId, long poolId, long personId, BigDecimal share, LocalDate from,
            LocalDate to) {
        jdbc.update("INSERT INTO pool_member (sheet_id, pool_id, person_id, share, from_date, to_date)"
                + " VALUES (?, ?, ?, ?, ?, ?)", sheetId, poolId, personId, share, from, to);
    }

    /** The pool this pool is a member of, or null when it is a member of none. */
    public Long parent(String sheetId, long poolId) {
        List<Long> found = jdbc.queryForList(
                "SELECT pool_id FROM pool_member WHERE sheet_id = ? AND member_pool_id = ?", Long.class, sheetId,
                poolId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The pools that are members of this pool. */
    public List<Long> children(String sheetId, long poolId) {
        return jdbc.queryForList(
                "SELECT member_pool_id FROM pool_member WHERE sheet_id = ? AND pool_id = ? AND member_pool_id IS NOT NULL",
                Long.class, sheetId, poolId);
    }

    public void addPoolMember(String sheetId, long poolId, long memberPoolId, BigDecimal share, LocalDate from,
            LocalDate to) {
        jdbc.update("INSERT INTO pool_member (sheet_id, pool_id, member_pool_id, share, from_date, to_date)"
                + " VALUES (?, ?, ?, ?, ?, ?)", sheetId, poolId, memberPoolId, share, from, to);
    }
}
