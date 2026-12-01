package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's pools and their members. */
@Repository
public class PoolRepository {
    private final JdbcTemplate jdbc;

    public PoolRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The id of the pool of that name on the sheet (compared as names are: case ignored); empty when none. */
    public Optional<Long> find(String sheetId, String name) {
        return jdbc.queryForList("SELECT id FROM pool WHERE sheet_id = ? AND LOWER(name) = ?", Long.class, sheetId,
                name.toLowerCase(Locale.ROOT)).stream().findFirst();
    }

    /** Add a pool; false when the sheet already has a pool of that name. */
    public boolean add(String sheetId, String name) {
        if (find(sheetId, name).isPresent()) {
            return false;
        }
        jdbc.update("INSERT INTO pool (sheet_id, name) VALUES (?, ?)", sheetId, name);
        return true;
    }

    /** Whether the person is already a member of the pool. */
    public boolean isMember(String sheetId, long poolId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool_member WHERE sheet_id = ? AND pool_id = ? AND person_id = ?",
                Integer.class, sheetId, poolId, personId);
        return n != null && n > 0;
    }

    /** Add another pool as a member of the pool with a share percent. */
    public void addPoolMember(String sheetId, long poolId, long memberPoolId, BigDecimal share, LocalDate from,
            LocalDate to) {
        jdbc.update("INSERT INTO pool_member (sheet_id, pool_id, member_pool_id, share, from_date, to_date) "
                + "VALUES (?, ?, ?, ?, ?, ?)", sheetId, poolId, memberPoolId, share, sqlDate(from), sqlDate(to));
    }

    /** The pool each pool of the sheet is a member of, by member pool id. */
    public Map<Long, Long> parents(String sheetId) {
        Map<Long, Long> out = new LinkedHashMap<>();
        jdbc.query("SELECT pool_id, member_pool_id FROM pool_member WHERE sheet_id = ? AND member_pool_id IS NOT NULL",
                rs -> {
                    out.put(rs.getLong("member_pool_id"), rs.getLong("pool_id"));
                }, sheetId);
        return out;
    }

    /** Add a member to the pool with a share percent. */
    public void addMember(String sheetId, long poolId, long personId, BigDecimal share, LocalDate from,
            LocalDate to) {
        jdbc.update("INSERT INTO pool_member (sheet_id, pool_id, person_id, share, from_date, to_date) "
                + "VALUES (?, ?, ?, ?, ?, ?)", sheetId, poolId, personId, share, sqlDate(from), sqlDate(to));
    }

    private static Date sqlDate(LocalDate d) {
        return d == null ? null : Date.valueOf(d);
    }

    private static String text(Date d) {
        return d == null ? null : d.toLocalDate().toString();
    }

    /** Whether a membership's dates (either may be null) include the day; a null day includes every membership. */
    static boolean inForce(String from, String to, LocalDate day) {
        if (day == null) {
            return true;
        }
        return (from == null || !day.isBefore(LocalDate.parse(from))) && (to == null || !day.isAfter(LocalDate.parse(to)));
    }

    /**
     * The sheet's pools, in the order they were added, each with its members in the order they joined, its
     * total share (a retired member's share counts as 0.00, and a member whose dates do not include the sheet's
     * today is left out) and whether it is balanced (the total is 100.00).
     */
    public List<PoolResponse> list(String sheetId) {
        Map<Long, String> names = new LinkedHashMap<>();
        jdbc.query("SELECT id, name FROM pool WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    names.put(rs.getLong("id"), rs.getString("name"));
                }, sheetId);
        Map<Long, List<PoolMemberResponse>> members = new LinkedHashMap<>();
        jdbc.query("SELECT m.pool_id, m.person_id, p.name, m.share, p.retired_from, q.name AS pool_name, "
                + "m.from_date, m.to_date "
                + "FROM pool_member m LEFT JOIN person p ON p.id = m.person_id "
                + "LEFT JOIN pool q ON q.id = m.member_pool_id WHERE m.sheet_id = ? ORDER BY m.id", rs -> {
                    String share = rs.getBigDecimal("share").setScale(2).toPlainString();
                    String poolName = rs.getString("pool_name");
                    String from = text(rs.getDate("from_date"));
                    String to = text(rs.getDate("to_date"));
                    PoolMemberResponse member = poolName != null
                            ? new PoolMemberResponse(null, poolName, share, false, poolName, from, to)
                            : new PoolMemberResponse(rs.getLong("person_id"), rs.getString("name"), share,
                                    rs.getDate("retired_from") != null, null, from, to);
                    members.computeIfAbsent(rs.getLong("pool_id"), k -> new ArrayList<>()).add(member);
                }, sheetId);
        LocalDate today = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId).stream()
                .findFirst().map(Date::toLocalDate).orElse(null);
        List<PoolResponse> out = new ArrayList<>();
        for (Map.Entry<Long, String> pool : names.entrySet()) {
            List<PoolMemberResponse> mine = members.getOrDefault(pool.getKey(), List.of());
            BigDecimal total = BigDecimal.ZERO.setScale(2);
            for (PoolMemberResponse m : mine) {
                if (!m.retired() && inForce(m.from(), m.to(), today)) {
                    total = total.add(new BigDecimal(m.share()));
                }
            }
            out.add(new PoolResponse(pool.getValue(), mine, total.setScale(2).toPlainString(),
                    total.compareTo(new BigDecimal("100.00")) == 0));
        }
        return out;
    }
}
