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
                            .add(new PoolResponse.Member(rs.getLong(2), rs.getString(3), share.toPlainString(), retired, ""));
                    if (!retired) totals.merge(poolId, share, BigDecimal::add);
                }, sheetId);
        BigDecimal pot = pot(sheetId);
        List<PoolResponse> out = new ArrayList<>();
        pools.forEach((id, name) -> {
            BigDecimal total = totals.getOrDefault(id, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            boolean balanced = total.compareTo(HUNDRED) == 0;
            List<PoolResponse.Member> list = members.getOrDefault(id, List.of());
            out.add(new PoolResponse(id, name, total.toPlainString(), balanced,
                    balanced && pot != null ? cuts(pot, list) : list));
        });
        return out;
    }

    /** The sheet's pot (two decimals), or null when it has none. */
    private BigDecimal pot(String sheetId) {
        List<String> found = jdbc.queryForList(
                "SELECT setting_value FROM sheet_setting WHERE sheet_id = ? AND setting_key = 'pot'", String.class,
                sheetId);
        String v = found.isEmpty() || found.get(0) == null ? "" : found.get(0).trim();
        return v.isEmpty() ? null : new BigDecimal(v).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Each member's cut of the pot: the pot times their share over 100, half to even to two decimals (a
     * retired member cuts 0.00); the remainder goes to the member with the largest share, the earliest
     * added on a tie, so the cuts total the pot.
     */
    private static List<PoolResponse.Member> cuts(BigDecimal pot, List<PoolResponse.Member> members) {
        List<BigDecimal> cuts = new ArrayList<>();
        BigDecimal sum = BigDecimal.ZERO;
        int largest = -1;
        BigDecimal largestShare = null;
        for (int i = 0; i < members.size(); i++) {
            PoolResponse.Member m = members.get(i);
            BigDecimal share = m.retired() ? BigDecimal.ZERO : new BigDecimal(m.share());
            BigDecimal cut = m.retired() ? BigDecimal.ZERO.setScale(2)
                    : pot.multiply(share).divide(HUNDRED, 2, RoundingMode.HALF_EVEN);
            cuts.add(cut);
            sum = sum.add(cut);
            if (largestShare == null || share.compareTo(largestShare) > 0) {
                largest = i;
                largestShare = share;
            }
        }
        if (largest >= 0) cuts.set(largest, cuts.get(largest).add(pot.subtract(sum)));
        List<PoolResponse.Member> out = new ArrayList<>();
        for (int i = 0; i < members.size(); i++) out.add(members.get(i).withCut(cuts.get(i).toPlainString()));
        return out;
    }

    /**
     * Moves every pool membership of one person to another: where the other is a member already, the
     * share is added to theirs.
     */
    public void moveMembers(long fromPersonId, long toPersonId) {
        jdbc.update("UPDATE pool_member t SET share = share + (SELECT f.share FROM pool_member f WHERE f.pool_id = t.pool_id"
                + " AND f.person_id = ?) WHERE t.person_id = ? AND EXISTS (SELECT 1 FROM pool_member f WHERE f.pool_id = t.pool_id"
                + " AND f.person_id = ?)", fromPersonId, toPersonId, fromPersonId);
        jdbc.update("DELETE FROM pool_member WHERE person_id = ? AND pool_id IN (SELECT pool_id FROM pool_member WHERE person_id = ?)",
                fromPersonId, toPersonId);
        jdbc.update("UPDATE pool_member SET person_id = ? WHERE person_id = ?", toPersonId, fromPersonId);
    }
}
