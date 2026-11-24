package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each sheet's pools and their members. */
@Repository
public class PoolStore {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    private final JdbcTemplate jdbc;

    public PoolStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's pools in the order added, each with its members in the order added and its totals. */
    public List<Pool> list(String sheetId) {
        Map<Long, String> names = new LinkedHashMap<>();
        jdbc.query("SELECT id, name FROM pool WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    names.put(rs.getLong(1), rs.getString(2));
                }, sheetId);
        Map<Long, List<PoolMember>> members = new LinkedHashMap<>();
        jdbc.query("SELECT m.pool_id, p.id, p.name, m.share, p.retired_from FROM pool_member m"
                + " JOIN pool o ON o.id = m.pool_id JOIN person p ON p.id = m.person_id"
                + " WHERE o.sheet_id = ? ORDER BY m.id", rs -> {
                    members.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                            .add(new PoolMember(rs.getLong(2), rs.getString(3),
                                    rs.getBigDecimal(4).setScale(2, RoundingMode.UNNECESSARY).toPlainString(),
                                    rs.getDate(5) != null, ""));
                }, sheetId);
        BigDecimal pot = pot(sheetId);
        List<Pool> out = new ArrayList<>();
        names.forEach((id, name) -> {
            List<PoolMember> list = members.getOrDefault(id, List.of());
            BigDecimal total = BigDecimal.ZERO.setScale(2);
            for (PoolMember m : list) {
                if (!m.retired()) total = total.add(new BigDecimal(m.share()));
            }
            boolean balanced = total.compareTo(HUNDRED) == 0;
            out.add(new Pool(name, balanced && pot != null ? cuts(list, pot) : list, total.toPlainString(), balanced));
        });
        return out;
    }

    /** The sheet's pot (two decimals); null when none. */
    private BigDecimal pot(String sheetId) {
        List<BigDecimal> found = jdbc.query("SELECT pot FROM sheet WHERE id = ?", (rs, i) -> {
            long v = rs.getLong(1);
            return rs.wasNull() ? null : BigDecimal.valueOf(v, 2);
        }, sheetId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The members of a balanced pool, each with their cut of the pot: the pot times their share over
     *  100, rounded half to even to two decimals (a retired member's 0.00); the remainder (the pot less
     *  the cuts) goes to the member with the largest share, the earliest added on a tie. */
    private static List<PoolMember> cuts(List<PoolMember> list, BigDecimal pot) {
        List<BigDecimal> cuts = new ArrayList<>();
        BigDecimal sum = BigDecimal.ZERO.setScale(2);
        int largest = -1;
        for (int i = 0; i < list.size(); i++) {
            PoolMember m = list.get(i);
            BigDecimal cut = BigDecimal.ZERO.setScale(2);
            if (!m.retired()) {
                BigDecimal share = new BigDecimal(m.share());
                cut = pot.multiply(share).divide(HUNDRED, 2, RoundingMode.HALF_EVEN);
                if (largest < 0 || share.compareTo(new BigDecimal(list.get(largest).share())) > 0) largest = i;
            }
            cuts.add(cut);
            sum = sum.add(cut);
        }
        if (largest >= 0) cuts.set(largest, cuts.get(largest).add(pot.subtract(sum)));
        List<PoolMember> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) out.add(list.get(i).withCut(cuts.get(i).toPlainString()));
        return out;
    }

    /** The pool's id on the sheet; null when there is none by that name. */
    public Long find(String sheetId, String name) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM pool WHERE sheet_id = ? AND name = ?", Long.class,
                sheetId, name);
        return ids.isEmpty() ? null : ids.get(0);
    }

    /** Add a pool; false when the sheet already has one by that name. */
    public synchronized boolean add(String sheetId, String name, String user) {
        if (find(sheetId, name) != null) return false;
        jdbc.update("INSERT INTO pool (sheet_id, name, added_by) VALUES (?, ?, ?)", sheetId, name, user);
        return true;
    }

    /** Add a member to a pool; false when the person is already in it. */
    public synchronized boolean addMember(long poolId, long personId, BigDecimal share, String user) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool_member WHERE pool_id = ? AND person_id = ?",
                Integer.class, poolId, personId);
        if (n != null && n > 0) return false;
        jdbc.update("INSERT INTO pool_member (pool_id, person_id, share, added_by) VALUES (?, ?, ?, ?)", poolId,
                personId, share, user);
        return true;
    }
}
