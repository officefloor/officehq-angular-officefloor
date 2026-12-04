package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The stored pools: per sheet, each (trimmed) name at most once, each person at most once per pool. */
@Service
public class PoolStore {

    private final JdbcTemplate jdbc;

    public PoolStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's pools in the order added, each with its members (people and pools) in the order added. */
    public List<Pool> list(String sheetId) {
        Map<String, List<PoolMember>> pools = new LinkedHashMap<>();
        jdbc.query("SELECT name FROM pool WHERE sheet_id = ? ORDER BY seq",
                rs -> {
                    pools.put(rs.getString(1), new ArrayList<>());
                }, sheetId);
        jdbc.query("SELECT pool, person_id, name, share, from_date, to_date, seq FROM ("
                + " SELECT m.pool, m.person_id, p.name, m.share, m.from_date, m.to_date, m.seq FROM pool_member m"
                + " JOIN person p ON p.id = m.person_id AND p.sheet_id = m.sheet_id WHERE m.sheet_id = ?"
                + " UNION ALL SELECT s.pool, NULL, s.member_pool, s.share, s.from_date, s.to_date, s.seq"
                + " FROM pool_sub s WHERE s.sheet_id = ?"
                + ") ORDER BY seq",
                rs -> {
                    List<PoolMember> members = pools.get(rs.getString(1));
                    if (members != null) {
                        long id = rs.getLong(2);
                        boolean person = !rs.wasNull();
                        members.add(new PoolMember(person ? id : null, rs.getString(3),
                                rs.getBigDecimal(4).setScale(2).toPlainString(), person ? null : rs.getString(3),
                                dateText(rs.getDate(5)), dateText(rs.getDate(6))));
                    }
                }, sheetId, sheetId);
        List<Pool> out = new ArrayList<>();
        pools.forEach((name, members) -> out.add(new Pool(name, members, false)));
        out.addAll(crewPools(sheetId));
        return out;
    }

    private record CrewPerson(String crew, long personId, String name) {
    }

    /**
     * Each crew as a pool, in the order the crews were added: the lead then the members in the order added, at equal
     * shares of 100.00 (each rounded half to even), the remainder on the first (the lead, unless they have left the
     * sheet).
     */
    private List<Pool> crewPools(String sheetId) {
        Map<String, List<CrewPerson>> crews = new LinkedHashMap<>();
        jdbc.query("SELECT c.name, c.lead_id, p.name FROM crew c LEFT JOIN person p ON p.id = c.lead_id AND p.sheet_id = c.sheet_id"
                + " WHERE c.sheet_id = ? ORDER BY c.seq", rs -> {
                    List<CrewPerson> l = new ArrayList<>();
                    if (rs.getString(3) != null) { // a lead who has left the sheet is not a member
                        l.add(new CrewPerson(rs.getString(1), rs.getLong(2), rs.getString(3)));
                    }
                    crews.put(rs.getString(1), l);
                }, sheetId);
        jdbc.query("SELECT m.crew, m.person_id, p.name FROM crew_member m"
                + " JOIN person p ON p.id = m.person_id AND p.sheet_id = m.sheet_id WHERE m.sheet_id = ? ORDER BY m.seq",
                rs -> {
                    List<CrewPerson> l = crews.get(rs.getString(1));
                    if (l != null) {
                        l.add(new CrewPerson(rs.getString(1), rs.getLong(2), rs.getString(3)));
                    }
                }, sheetId);
        List<Pool> out = new ArrayList<>();
        crews.forEach((name, people) -> {
            if (people.isEmpty()) {
                out.add(new Pool(name, new ArrayList<>(), true));
                return;
            }
            BigDecimal n = BigDecimal.valueOf(people.size());
            BigDecimal each = HUNDRED.divide(n, 2, java.math.RoundingMode.HALF_EVEN);
            BigDecimal lead = HUNDRED.subtract(each.multiply(n.subtract(BigDecimal.ONE)));
            List<PoolMember> members = new ArrayList<>();
            for (int i = 0; i < people.size(); i++) {
                CrewPerson c = people.get(i);
                members.add(new PoolMember(c.personId(), c.name(), (i == 0 ? lead : each).setScale(2).toPlainString(),
                        null, null, null));
            }
            out.add(new Pool(name, members, true));
        });
        return out;
    }

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    /** Whether the name is a crew of the sheet (a crew is a pool whose members are the crew's). */
    private boolean isCrew(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew WHERE sheet_id = ? AND name = ?", Integer.class,
                sheetId, name);
        return n != null && n > 0;
    }

    private static String dateText(java.sql.Date d) {
        return d == null ? null : d.toLocalDate().toString();
    }

    private static java.sql.Date sqlDate(String d) {
        return d == null ? null : java.sql.Date.valueOf(d);
    }

    /** The next member seq of the sheet, one sequence across person and pool members. */
    private Long nextMemberSeq(String sheetId) {
        return jdbc.queryForObject("SELECT GREATEST(COALESCE((SELECT MAX(seq) FROM pool_member WHERE sheet_id = ?), 0),"
                + " COALESCE((SELECT MAX(seq) FROM pool_sub WHERE sheet_id = ?), 0)) + 1", Long.class, sheetId, sheetId);
    }

    /** The pool the given pool is a member of; null: none. */
    private String parentOf(String sheetId, String pool) {
        List<String> p = jdbc.queryForList("SELECT pool FROM pool_sub WHERE sheet_id = ? AND member_pool = ?",
                String.class, sheetId, pool);
        return p.isEmpty() ? null : p.get(0);
    }

    /** How many pools deep the chain below the given pool runs, the pool itself counted. */
    private int height(String sheetId, String pool, int guard) {
        if (guard > 10) {
            return guard;
        }
        int h = 0;
        for (String child : jdbc.queryForList("SELECT member_pool FROM pool_sub WHERE sheet_id = ? AND pool = ?",
                String.class, sheetId, pool)) {
            h = Math.max(h, height(sheetId, child, guard + 1));
        }
        return h + 1;
    }

    private boolean has(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool WHERE sheet_id = ? AND name = ?", Integer.class,
                sheetId, name);
        return n != null && n > 0;
    }

    /** Add a pool; refused (nothing written) when the name is already a pool. */
    public Pool add(String sheetId, String name) throws InvalidSheetRequestException {
        if (has(sheetId, name)) {
            throw new InvalidSheetRequestException("\"" + name + "\" is already a pool.");
        }
        if (isCrew(sheetId, name)) {
            throw new InvalidSheetRequestException("\"" + name + "\" is already a crew.");
        }
        Long seq = jdbc.queryForObject("SELECT COALESCE(MAX(seq), 0) + 1 FROM pool WHERE sheet_id = ?", Long.class,
                sheetId);
        jdbc.update("INSERT INTO pool (sheet_id, name, seq) VALUES (?, ?, ?)", sheetId, name, seq);
        return new Pool(name, List.of(), false);
    }

    /** Add a person to a pool; refused (nothing written) when the pool or person is unknown, or already a member. */
    public PoolMember addMember(String sheetId, String pool, long personId, BigDecimal share, String from, String to)
            throws InvalidSheetRequestException {
        refuseCrew(sheetId, pool);
        if (!has(sheetId, pool)) {
            throw new InvalidSheetRequestException("There is no pool \"" + pool + "\".");
        }
        List<String> names = jdbc.queryForList("SELECT name FROM person WHERE sheet_id = ? AND id = ?", String.class,
                sheetId, personId);
        if (names.isEmpty()) {
            throw new InvalidSheetRequestException("Choose a person on the sheet.");
        }
        String name = names.get(0);
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM pool_member WHERE sheet_id = ? AND pool = ? AND person_id = ?", Integer.class,
                sheetId, pool, personId);
        if (n != null && n > 0) {
            throw new InvalidSheetRequestException(name + " is already in pool \"" + pool + "\".");
        }
        Long seq = nextMemberSeq(sheetId);
        jdbc.update("INSERT INTO pool_member (sheet_id, pool, person_id, share, seq, from_date, to_date)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)", sheetId, pool, personId, share, seq, sqlDate(from), sqlDate(to));
        return new PoolMember(personId, name, share.setScale(2).toPlainString(), null, from, to);
    }

    /** A crew's pool takes its members from the crew: none may be added to it here. */
    private void refuseCrew(String sheetId, String pool) throws InvalidSheetRequestException {
        if (isCrew(sheetId, pool)) {
            throw new InvalidSheetRequestException("Pool \"" + pool + "\" is a crew: add members to the crew.");
        }
    }

    /** The deepest a chain of pools may run. */
    static final int MAX_DEPTH = 3;

    /**
     * Add another pool as a member of a pool; refused (nothing written) when either pool is unknown, the member is
     * already a member of a pool, the pool would contain itself through any chain, or the chain would be more than
     * three pools deep.
     */
    public PoolMember addPoolMember(String sheetId, String pool, String memberPool, BigDecimal share, String from,
            String to)
            throws InvalidSheetRequestException {
        refuseCrew(sheetId, pool);
        if (!has(sheetId, pool)) {
            throw new InvalidSheetRequestException("There is no pool \"" + pool + "\".");
        }
        if (!has(sheetId, memberPool) && !isCrew(sheetId, memberPool)) {
            throw new InvalidSheetRequestException("There is no pool \"" + memberPool + "\".");
        }
        if (pool.equals(memberPool)) {
            throw new InvalidSheetRequestException("A pool cannot be a member of itself.");
        }
        String parent = parentOf(sheetId, memberPool);
        if (parent != null) {
            throw new InvalidSheetRequestException(
                    "Pool \"" + memberPool + "\" is already a member of pool \"" + parent + "\".");
        }
        // the pools above (and including) the pool: the member may be none of them, and they count toward the depth
        int above = 0;
        for (String p = pool; p != null && above <= 10; p = parentOf(sheetId, p)) {
            if (p.equals(memberPool)) {
                throw new InvalidSheetRequestException(
                        "Pool \"" + pool + "\" cannot contain itself through pool \"" + memberPool + "\".");
            }
            above++;
        }
        if (above + height(sheetId, memberPool, 0) > MAX_DEPTH) {
            throw new InvalidSheetRequestException("A chain of pools is at most " + MAX_DEPTH + " deep.");
        }
        Long seq = nextMemberSeq(sheetId);
        jdbc.update("INSERT INTO pool_sub (sheet_id, pool, member_pool, share, seq, from_date, to_date)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)", sheetId, pool, memberPool, share, seq, sqlDate(from), sqlDate(to));
        return new PoolMember(null, memberPool, share.setScale(2).toPlainString(), memberPool, from, to);
    }
}
