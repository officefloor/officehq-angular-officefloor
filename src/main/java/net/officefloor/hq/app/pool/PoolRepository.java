package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

/** Data access for the pools on a sheet and their members. */
@Repository
public class PoolRepository {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    private final JdbcTemplate jdbc;

    public PoolRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** A name as it is compared for repeats: ignoring case. */
    public static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public boolean sheetExists(String sheetId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, sheetId);
        return n != null && n > 0;
    }

    public boolean exists(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool WHERE sheet_id = ? AND name_key = ?",
                Integer.class, sheetId, key(name));
        return n != null && n > 0;
    }

    /** The pool's name, or null when the sheet has no such pool. */
    public String poolName(String sheetId, long poolId) {
        List<String> names = jdbc.queryForList("SELECT name FROM pool WHERE sheet_id = ? AND id = ?", String.class,
                sheetId, poolId);
        return names.isEmpty() ? null : names.get(0);
    }

    /** The person's name, or null when the sheet has no such person. */
    public String personName(String sheetId, long personId) {
        List<String> names = jdbc.queryForList("SELECT name FROM person WHERE sheet_id = ? AND id = ?", String.class,
                sheetId, personId);
        return names.isEmpty() ? null : names.get(0);
    }

    public boolean isMember(long poolId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool_member WHERE pool_id = ? AND person_id = ?",
                Integer.class, poolId, personId);
        return n != null && n > 0;
    }

    public void add(String sheetId, String name, String by) {
        jdbc.update("INSERT INTO pool (sheet_id, name, name_key, added_by) VALUES (?, ?, ?, ?)", sheetId, name,
                key(name), by);
    }

    public void addMember(long poolId, long personId, BigDecimal share, String by) {
        jdbc.update("INSERT INTO pool_member (pool_id, person_id, share, added_by) VALUES (?, ?, ?, ?)", poolId,
                personId, share, by);
    }

    /** The pools on the sheet in the order added, each with its members in the order added. */
    public List<PoolResponse> list(String sheetId) {
        Map<Long, String> pools = new LinkedHashMap<>();
        jdbc.query("SELECT id, name FROM pool WHERE sheet_id = ? ORDER BY id",
                (RowCallbackHandler) rs -> {
                    pools.put(rs.getLong(1), rs.getString(2));
                }, sheetId);
        Map<Long, List<PoolResponse.Member>> members = new LinkedHashMap<>();
        Map<Long, BigDecimal> totals = new LinkedHashMap<>();
        jdbc.query("SELECT m.pool_id, m.person_id, p.name, m.share, p.retired_from FROM pool_member m"
                + " JOIN pool o ON o.id = m.pool_id JOIN person p ON p.id = m.person_id"
                + " WHERE o.sheet_id = ? ORDER BY m.id",
                (RowCallbackHandler) rs -> {
                    long poolId = rs.getLong(1);
                    BigDecimal share = rs.getBigDecimal(4).setScale(2, RoundingMode.HALF_UP);
                    boolean retired = rs.getDate(5) != null;
                    members.computeIfAbsent(poolId, k -> new ArrayList<>())
                            .add(new PoolResponse.Member(rs.getLong(2), rs.getString(3), share.toPlainString(), retired));
                    if (!retired) totals.merge(poolId, share, BigDecimal::add);
                }, sheetId);
        List<PoolResponse> out = new ArrayList<>();
        pools.forEach((id, name) -> {
            BigDecimal total = totals.getOrDefault(id, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            out.add(new PoolResponse(id, name, total.toPlainString(), total.compareTo(HUNDRED) == 0,
                    members.getOrDefault(id, List.of())));
        });
        return out;
    }
}
