package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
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

    /** The sheet's pools in the order added, each with its members in the order added. */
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
        return out;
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
