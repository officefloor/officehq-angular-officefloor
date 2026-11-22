package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.util.ArrayList;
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
        Map<String, List<Pool.Member>> members = new LinkedHashMap<>();
        for (String name : jdbc.queryForList("SELECT name FROM pool WHERE sheet_id = ? ORDER BY position", String.class, sheetId)) {
            members.put(name, new ArrayList<>());
        }
        jdbc.query("SELECT m.pool_name, m.person_id, p.name, m.share, p.retired_from FROM pool_member m"
                + " JOIN person p ON p.id = m.person_id WHERE m.sheet_id = ? ORDER BY m.position", rs -> {
                    List<Pool.Member> list = members.get(rs.getString(1));
                    if (list != null) {
                        list.add(new Pool.Member(rs.getLong(2), rs.getString(3), rs.getBigDecimal(4), rs.getDate(5) != null));
                    }
                }, sheetId);
        return members.entrySet().stream().map(e -> new Pool(e.getKey(), List.copyOf(e.getValue()))).toList();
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

    /** Add a member to a pool, after its others. */
    public void addMember(String sheetId, String pool, long personId, BigDecimal share) {
        jdbc.update("INSERT INTO pool_member (sheet_id, pool_name, person_id, share, position) VALUES (?, ?, ?, ?,"
                + " (SELECT COALESCE(MAX(position), 0) + 1 FROM pool_member WHERE sheet_id = ? AND pool_name = ?))",
                sheetId, pool, personId, share, sheetId, pool);
    }
}
