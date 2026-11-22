package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for a sheet's pools and their members. */
@Repository
public class PoolRepository {

    private final JdbcTemplate jdbc;

    public PoolRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's pools, in the order added, each with its members in the order added. */
    public List<Pool> list(String sheetId) {
        record Placed(int position, Pool.Member member) {
        }
        Map<String, List<Placed>> members = new LinkedHashMap<>();
        for (String name : jdbc.queryForList("SELECT name FROM pool WHERE sheet_id = ? ORDER BY position", String.class, sheetId)) {
            members.put(name, new ArrayList<>());
        }
        jdbc.query("SELECT m.pool_name, m.person_id, p.name, m.share, p.retired_from, m.position, m.from_date, m.to_date FROM pool_member m"
                + " JOIN person p ON p.id = m.person_id WHERE m.sheet_id = ?", rs -> {
                    List<Placed> list = members.get(rs.getString(1));
                    if (list != null) {
                        list.add(new Placed(rs.getInt(6),
                                new Pool.Member(rs.getLong(2), rs.getString(3), rs.getBigDecimal(4), rs.getDate(5) != null, null,
                                        date(rs.getDate(7)), date(rs.getDate(8)))));
                    }
                }, sheetId);
        jdbc.query("SELECT pool_name, member_pool, share, position, from_date, to_date FROM pool_member_pool WHERE sheet_id = ?", rs -> {
            List<Placed> list = members.get(rs.getString(1));
            if (list != null) {
                String member = rs.getString(2);
                list.add(new Placed(rs.getInt(4), new Pool.Member(0, member, rs.getBigDecimal(3), false, member,
                        date(rs.getDate(5)), date(rs.getDate(6)))));
            }
        }, sheetId);
        List<Pool> out = new ArrayList<>(members.entrySet().stream().map(e -> new Pool(e.getKey(), e.getValue().stream()
                .sorted(Comparator.comparingInt(Placed::position)).map(Placed::member).toList())).toList());
        out.addAll(crews(sheetId));
        return out;
    }

    /**
     * The sheet's crews as pools, in the order added: the lead then the members in the order added, at equal shares
     * (100.00 split equally, each rounded half to even to two decimals, the remainder on the first: the lead, or the
     * first member of a crew whose lead has left the sheet).
     */
    private List<Pool> crews(String sheetId) {
        record Who(long id, String name, boolean retired) {
        }
        Map<String, List<Who>> crews = new LinkedHashMap<>();
        jdbc.query("SELECT c.name, p.id, p.name, p.retired_from FROM crew c LEFT JOIN person p ON p.id = c.lead_person_id"
                + " WHERE c.sheet_id = ? ORDER BY c.position", rs -> {
                    List<Who> list = new ArrayList<>();
                    if (rs.getString(3) != null) {
                        list.add(new Who(rs.getLong(2), rs.getString(3), rs.getDate(4) != null));
                    }
                    crews.put(rs.getString(1), list);
                }, sheetId);
        jdbc.query("SELECT m.crew_name, p.id, p.name, p.retired_from FROM crew_member m JOIN person p ON p.id = m.person_id"
                + " WHERE m.sheet_id = ? ORDER BY m.position", rs -> {
                    List<Who> list = crews.get(rs.getString(1));
                    if (list != null) {
                        list.add(new Who(rs.getLong(2), rs.getString(3), rs.getDate(4) != null));
                    }
                }, sheetId);
        List<Pool> out = new ArrayList<>();
        BigDecimal whole = new BigDecimal("100.00");
        for (var e : crews.entrySet()) {
            int n = e.getValue().size();
            if (n == 0) {
                out.add(new Pool(e.getKey(), List.of(), true));
                continue;
            }
            BigDecimal each = whole.divide(BigDecimal.valueOf(n), 2, java.math.RoundingMode.HALF_EVEN);
            BigDecimal lead = whole.subtract(each.multiply(BigDecimal.valueOf(n - 1)));
            List<Pool.Member> list = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                Who w = e.getValue().get(i);
                list.add(new Pool.Member(w.id(), w.name(), i == 0 ? lead : each, w.retired()));
            }
            out.add(new Pool(e.getKey(), list, true));
        }
        return out;
    }

    /** Whether the sheet has a crew of the name (a crew is also a pool). */
    public boolean crewExists(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew WHERE sheet_id = ? AND name = ?", Integer.class, sheetId, name);
        return n != null && n > 0;
    }

    private static LocalDate date(java.sql.Date d) {
        return d == null ? null : d.toLocalDate();
    }

    /** Whether the sheet has a pool of the name. */
    public boolean exists(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool WHERE sheet_id = ? AND name = ?", Integer.class, sheetId, name);
        return n != null && n > 0;
    }

    /** Whether the person is already in the sheet's pool. */
    public boolean isMember(String sheetId, String pool, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool_member WHERE sheet_id = ? AND pool_name = ? AND person_id = ?",
                Integer.class, sheetId, pool, personId);
        return n != null && n > 0;
    }

    /** The pool the sheet's pool is a member of, if any. */
    public Optional<String> parentOf(String sheetId, String pool) {
        return jdbc.queryForList("SELECT pool_name FROM pool_member_pool WHERE sheet_id = ? AND member_pool = ?", String.class,
                sheetId, pool).stream().findFirst();
    }

    /** The pools that are members of the sheet's pool. */
    public List<String> childrenOf(String sheetId, String pool) {
        return jdbc.queryForList("SELECT member_pool FROM pool_member_pool WHERE sheet_id = ? AND pool_name = ?", String.class,
                sheetId, pool);
    }

    /** The name of the sheet's person of the id, if any. */
    public Optional<String> personName(String sheetId, long personId) {
        return jdbc.queryForList("SELECT name FROM person WHERE sheet_id = ? AND id = ?", String.class, sheetId, personId)
                .stream().findFirst();
    }

    /** Add a pool, after the sheet's others. */
    public void add(String sheetId, String name) {
        jdbc.update("INSERT INTO pool (sheet_id, name, position) VALUES (?, ?,"
                + " (SELECT COALESCE(MAX(position), 0) + 1 FROM pool WHERE sheet_id = ?))", sheetId, name, sheetId);
    }

    private static final String NEXT_POSITION = "(SELECT COALESCE(MAX(position), 0) + 1 FROM ("
            + "SELECT position FROM pool_member WHERE sheet_id = ? AND pool_name = ?"
            + " UNION ALL SELECT position FROM pool_member_pool WHERE sheet_id = ? AND pool_name = ?))";

    /** Add a person member to a pool, after its others. */
    public void addMember(String sheetId, String pool, long personId, BigDecimal share, LocalDate from, LocalDate to) {
        jdbc.update("INSERT INTO pool_member (sheet_id, pool_name, person_id, share, from_date, to_date, position)"
                + " VALUES (?, ?, ?, ?, ?, ?, " + NEXT_POSITION + ")", sheetId, pool, personId, share, from, to, sheetId, pool,
                sheetId, pool);
    }

    /** Add a pool member to a pool, after its others. */
    public void addPoolMember(String sheetId, String pool, String memberPool, BigDecimal share, LocalDate from, LocalDate to) {
        jdbc.update("INSERT INTO pool_member_pool (sheet_id, pool_name, member_pool, share, from_date, to_date, position)"
                + " VALUES (?, ?, ?, ?, ?, ?, " + NEXT_POSITION + ")", sheetId, pool, memberPool, share, from, to, sheetId, pool,
                sheetId, pool);
    }
}
