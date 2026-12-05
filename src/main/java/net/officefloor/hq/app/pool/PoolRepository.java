package net.officefloor.hq.app.pool;

import java.util.ArrayList;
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
        jdbc.query("SELECT m.pool_id, m.person_id, p.name, m.share_cents FROM pool_member m"
                + " JOIN pool o ON o.id = m.pool_id JOIN person p ON p.id = m.person_id"
                + " WHERE o.sheet_id = ? ORDER BY m.id", rs -> {
                    List<PoolResponse.Member> list = members.get(rs.getLong("pool_id"));
                    if (list != null) list.add(new PoolResponse.Member(String.valueOf(rs.getLong("person_id")),
                            rs.getString("name"), PoolResponse.percent(rs.getInt("share_cents"))));
                }, sheetId);
        List<PoolResponse> out = new ArrayList<>();
        names.forEach((id, name) -> out.add(new PoolResponse(name, members.get(id))));
        return out;
    }

    /** Adds the pool; false (writing nothing) when the sheet already has one by that name. */
    public boolean add(String sheetId, String name) {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", sheetId);
        Integer found = jdbc.queryForObject("SELECT COUNT(*) FROM pool WHERE sheet_id = ? AND name = ?",
                Integer.class, sheetId, name);
        if (found != null && found > 0) return false;
        jdbc.update("INSERT INTO pool (sheet_id, name) VALUES (?, ?)", sheetId, name);
        return true;
    }

    /** Adds the member and answers the person's name; refuses an unknown pool or person, or one already in it. */
    public String addMember(String sheetId, ValidPoolMember member) throws InvalidPoolException {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", sheetId);
        List<Long> pool = jdbc.queryForList("SELECT id FROM pool WHERE sheet_id = ? AND name = ?", Long.class,
                sheetId, member.pool());
        if (pool.isEmpty()) throw new InvalidPoolException("There is no pool \"" + member.pool() + "\" on the sheet.");
        List<String> person = jdbc.queryForList("SELECT name FROM person WHERE sheet_id = ? AND id = ?",
                String.class, sheetId, member.personId());
        if (person.isEmpty()) throw new InvalidPoolException("Choose a person on the sheet.");
        Integer found = jdbc.queryForObject("SELECT COUNT(*) FROM pool_member WHERE pool_id = ? AND person_id = ?",
                Integer.class, pool.get(0), member.personId());
        if (found != null && found > 0) {
            throw new InvalidPoolException(person.get(0) + " is already in the pool \"" + member.pool() + "\".");
        }
        jdbc.update("INSERT INTO pool_member (pool_id, person_id, share_cents) VALUES (?, ?, ?)", pool.get(0),
                member.personId(), member.shareCents());
        return person.get(0);
    }
}
