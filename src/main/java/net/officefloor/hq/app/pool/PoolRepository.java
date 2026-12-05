package net.officefloor.hq.app.pool;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's pools and their members, in the order they were added. */
@Repository
public class PoolRepository {

    private final JdbcTemplate jdbc;

    public PoolRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's pools with their members, in the order added (none for a sheet never used). */
    public List<PoolResponse> list(String sheetId) {
        Map<Long, String> names = new LinkedHashMap<>();
        Map<Long, List<PoolResponse.Member>> members = new LinkedHashMap<>();
        jdbc.query("SELECT id, name FROM pool WHERE sheet_id = ? ORDER BY id", rs -> {
            names.put(rs.getLong("id"), rs.getString("name"));
            members.put(rs.getLong("id"), new ArrayList<>());
        }, sheetId);
        jdbc.query("SELECT m.pool_id, m.person_id, p.name AS person_name, q.name AS pool_name, m.share_cents, m.from_date, m.to_date"
                + " FROM pool_member m JOIN pool o ON o.id = m.pool_id LEFT JOIN person p ON p.id = m.person_id"
                + " LEFT JOIN pool q ON q.id = m.member_pool_id WHERE o.sheet_id = ? ORDER BY m.id", rs -> {
                    List<PoolResponse.Member> list = members.get(rs.getLong("pool_id"));
                    if (list == null) return;
                    String share = PoolResponse.percent(rs.getInt("share_cents"));
                    java.sql.Date f = rs.getDate("from_date");
                    java.sql.Date t = rs.getDate("to_date");
                    String from = f == null ? null : f.toLocalDate().toString();
                    String to = t == null ? null : t.toLocalDate().toString();
                    String poolName = rs.getString("pool_name");
                    if (poolName != null) {
                        list.add(new PoolResponse.Member(null, poolName, poolName, share, from, to));
                    } else {
                        list.add(new PoolResponse.Member(String.valueOf(rs.getLong("person_id")),
                                null, rs.getString("person_name"), share, from, to));
                    }
                }, sheetId);
        List<PoolResponse> out = new ArrayList<>();
        names.forEach((id, name) -> out.add(new PoolResponse(name, members.get(id))));
        out.addAll(crewPools(sheetId));
        return out;
    }

    /**
     * Each crew as a pool, after the pools, in the order the crews were added: its lead then its members (in the order
     * added) at equal shares of 100.00, each rounded half to even, the remainder on the first (the lead, when it has one).
     */
    private List<PoolResponse> crewPools(String sheetId) {
        record Person(String id, String name) {}
        Map<Long, String> names = new LinkedHashMap<>();
        Map<Long, List<Person>> people = new LinkedHashMap<>();
        jdbc.query("SELECT c.id, c.name, c.lead_id, p.name AS lead_name FROM crew c LEFT JOIN person p ON p.id = c.lead_id"
                + " WHERE c.sheet_id = ? ORDER BY c.id", rs -> {
                    long id = rs.getLong("id");
                    names.put(id, rs.getString("name"));
                    List<Person> list = new ArrayList<>();
                    long leadId = rs.getLong("lead_id");
                    if (!rs.wasNull()) list.add(new Person(String.valueOf(leadId), rs.getString("lead_name")));
                    people.put(id, list);
                }, sheetId);
        jdbc.query("SELECT m.crew_id, m.person_id, p.name FROM crew_member m JOIN crew c ON c.id = m.crew_id"
                + " JOIN person p ON p.id = m.person_id WHERE c.sheet_id = ? ORDER BY m.id", rs -> {
                    List<Person> list = people.get(rs.getLong("crew_id"));
                    if (list != null) list.add(new Person(String.valueOf(rs.getLong("person_id")), rs.getString("name")));
                }, sheetId);
        List<PoolResponse> out = new ArrayList<>();
        names.forEach((id, name) -> {
            List<Person> list = people.get(id);
            int n = list.size();
            if (n == 0) {
                out.add(new PoolResponse(name, new ArrayList<>()));
                return;
            }
            int q = 10_000 / n;
            int r = 10_000 - q * n;
            int each = 2 * r > n || (2 * r == n && q % 2 == 1) ? q + 1 : q;
            List<PoolResponse.Member> members = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                int share = i == 0 ? 10_000 - each * (n - 1) : each;
                members.add(new PoolResponse.Member(list.get(i).id(), null, list.get(i).name(),
                        PoolResponse.percent(share), null, null));
            }
            out.add(new PoolResponse(name, members));
        });
        return out;
    }

    /** Adds the pool; false (writing nothing) when the sheet already has one by that name. */
    public boolean add(String sheetId, String name) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", sheetId);
        Integer found = jdbc.queryForObject("SELECT COUNT(*) FROM pool WHERE sheet_id = ? AND name = ?",
                Integer.class, sheetId, name);
        if (found != null && found > 0) return false;
        Integer crew = jdbc.queryForObject("SELECT COUNT(*) FROM crew WHERE sheet_id = ? AND name = ?",
                Integer.class, sheetId, name);
        if (crew != null && crew > 0) return false;
        jdbc.update("INSERT INTO pool (sheet_id, name) VALUES (?, ?)", sheetId, name);
        return true;
    }

    /** The longest chain of pools a pool can stand at the top of (1: it holds no pool). */
    public static final int MAX_DEPTH = 3;

    /**
     * Adds the member and answers its name (the person's, or the member pool's); refuses an unknown pool, person or
     * member pool, one already in it, a pool already a member of another, a pool that would contain itself, and a
     * chain of pools more than three deep.
     */
    public String addMember(String sheetId, ValidPoolMember member) throws InvalidPoolException {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", sheetId);
        List<Long> pool = jdbc.queryForList("SELECT id FROM pool WHERE sheet_id = ? AND name = ?", Long.class,
                sheetId, member.pool());
        if (pool.isEmpty()) throw new InvalidPoolException("There is no pool \"" + member.pool() + "\" on the sheet.");
        long poolId = pool.get(0);
        if (member.memberPool() != null) return addPoolMember(sheetId, poolId, member);
        List<String> person = jdbc.queryForList("SELECT name FROM person WHERE sheet_id = ? AND id = ?",
                String.class, sheetId, member.personId());
        if (person.isEmpty()) throw new InvalidPoolException("Choose a person on the sheet.");
        Integer found = jdbc.queryForObject("SELECT COUNT(*) FROM pool_member WHERE pool_id = ? AND person_id = ?",
                Integer.class, poolId, member.personId());
        if (found != null && found > 0) {
            throw new InvalidPoolException(person.get(0) + " is already in the pool \"" + member.pool() + "\".");
        }
        jdbc.update("INSERT INTO pool_member (pool_id, person_id, share_cents, from_date, to_date)"
                + " VALUES (?, ?, ?, ?, ?)", poolId, member.personId(), member.shareCents(), sqlDate(member.from()),
                sqlDate(member.to()));
        return person.get(0);
    }

    private String addPoolMember(String sheetId, long poolId, ValidPoolMember member) throws InvalidPoolException {
        String name = member.memberPool();
        List<Long> sub = jdbc.queryForList("SELECT id FROM pool WHERE sheet_id = ? AND name = ?", Long.class,
                sheetId, name);
        if (sub.isEmpty()) throw new InvalidPoolException("There is no pool \"" + name + "\" on the sheet.");
        long subId = sub.get(0);
        if (subId == poolId) {
            throw new InvalidPoolException("The pool \"" + name + "\" cannot be a member of itself.");
        }
        // parent of each pool that is a member of one; children of each pool
        Map<Long, Long> parent = new HashMap<>();
        Map<Long, List<Long>> children = new HashMap<>();
        Map<Long, String> names = new HashMap<>();
        jdbc.query("SELECT m.pool_id, m.member_pool_id, q.name FROM pool_member m JOIN pool q ON q.id = m.member_pool_id"
                + " WHERE q.sheet_id = ?", rs -> {
                    long p = rs.getLong("pool_id");
                    long c = rs.getLong("member_pool_id");
                    parent.put(c, p);
                    children.computeIfAbsent(p, k -> new ArrayList<>()).add(c);
                }, sheetId);
        jdbc.query("SELECT id, name FROM pool WHERE sheet_id = ?", rs -> {
            names.put(rs.getLong("id"), rs.getString("name"));
        }, sheetId);
        Long above = parent.get(subId);
        if (above != null) {
            throw new InvalidPoolException("The pool \"" + name + "\" is already a member of the pool \""
                    + names.get(above) + "\".");
        }
        // the pool, and every pool above it: none may be the member pool (it would contain itself)
        int depth = 1;
        for (Long p = poolId; p != null; p = parent.get(p)) {
            if (p == subId) {
                throw new InvalidPoolException("The pool \"" + member.pool() + "\" would contain itself through \""
                        + name + "\".");
            }
            if (p != poolId) depth++;
        }
        if (depth + height(subId, children) > MAX_DEPTH) {
            throw new InvalidPoolException("A chain of pools is at most " + MAX_DEPTH + " deep.");
        }
        jdbc.update("INSERT INTO pool_member (pool_id, member_pool_id, share_cents, from_date, to_date)"
                + " VALUES (?, ?, ?, ?, ?)", poolId, subId, member.shareCents(), sqlDate(member.from()),
                sqlDate(member.to()));
        return name;
    }

    private static java.sql.Date sqlDate(java.time.LocalDate d) {
        return d == null ? null : java.sql.Date.valueOf(d);
    }

    /** The longest chain of pools from this one down (1: it holds no pool). */
    private static int height(long pool, Map<Long, List<Long>> children) {
        int h = 0;
        for (long c : children.getOrDefault(pool, List.of())) h = Math.max(h, height(c, children));
        return h + 1;
    }
}
