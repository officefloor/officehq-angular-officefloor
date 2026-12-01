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
        out.addAll(crewPools(sheetId));
        return out;
    }

    /** Whether the sheet has a crew of that name (case ignored): a crew is also a pool, so the names are shared. */
    public boolean isCrew(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew WHERE sheet_id = ? AND LOWER(name) = ?",
                Integer.class, sheetId, name.toLowerCase(Locale.ROOT));
        return n != null && n > 0;
    }

    /**
     * The sheet's crews as pools, after the pools, in the order the crews were added: the lead then the members in
     * the order they joined, at equal shares of 100.00 (each rounded half to even to two decimals, the remainder on
     * the lead); a retired person's share counts as 0.00 towards the total.
     */
    private List<PoolResponse> crewPools(String sheetId) {
        Map<Long, String> names = new LinkedHashMap<>();
        Map<Long, List<Object[]>> people = new LinkedHashMap<>();
        jdbc.query("SELECT c.id, c.name, c.lead_id, p.name AS lead, p.retired_from FROM crew c "
                + "LEFT JOIN person p ON p.id = c.lead_id WHERE c.sheet_id = ? ORDER BY c.id", rs -> {
                    names.put(rs.getLong("id"), rs.getString("name"));
                    List<Object[]> mine = people.computeIfAbsent(rs.getLong("id"), k -> new ArrayList<>());
                    if (rs.getObject("lead_id") != null) { // a lead-less crew shares among its members
                        mine.add(new Object[] { rs.getLong("lead_id"), rs.getString("lead"),
                                rs.getDate("retired_from") != null });
                    }
                }, sheetId);
        jdbc.query("SELECT m.crew_id, m.person_id, p.name, p.retired_from FROM crew_member m "
                + "JOIN person p ON p.id = m.person_id WHERE m.sheet_id = ? ORDER BY m.id", rs -> {
                    List<Object[]> mine = people.get(rs.getLong("crew_id"));
                    if (mine != null) {
                        mine.add(new Object[] { rs.getLong("person_id"), rs.getString("name"),
                                rs.getDate("retired_from") != null });
                    }
                }, sheetId);
        BigDecimal hundred = new BigDecimal("100.00");
        List<PoolResponse> out = new ArrayList<>();
        for (Map.Entry<Long, String> crew : names.entrySet()) {
            List<Object[]> mine = people.get(crew.getKey());
            int n = mine.size();
            BigDecimal each = n == 0 ? BigDecimal.ZERO
                    : hundred.divide(BigDecimal.valueOf(n), 2, java.math.RoundingMode.HALF_EVEN);
            BigDecimal lead = hundred.subtract(each.multiply(BigDecimal.valueOf(n - 1)));
            List<PoolMemberResponse> members = new ArrayList<>();
            BigDecimal total = BigDecimal.ZERO.setScale(2);
            for (int i = 0; i < n; i++) {
                Object[] m = mine.get(i);
                BigDecimal share = (i == 0 ? lead : each).setScale(2);
                boolean retired = (Boolean) m[2];
                if (!retired) {
                    total = total.add(share);
                }
                members.add(new PoolMemberResponse((Long) m[0], (String) m[1], share.toPlainString(), retired, null,
                        null, null));
            }
            out.add(new PoolResponse(crew.getValue(), members, total.toPlainString(),
                    total.compareTo(hundred) == 0));
        }
        return out;
    }
}
