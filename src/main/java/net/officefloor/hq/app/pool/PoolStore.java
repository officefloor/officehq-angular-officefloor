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

    /** The sheet's pools in the order added, each with its members in the order added. */
    public List<Pool> list(String sheetId) {
        Map<String, List<PoolMember>> pools = new LinkedHashMap<>();
        jdbc.query("SELECT name FROM pool WHERE sheet_id = ? ORDER BY seq",
                rs -> {
                    pools.put(rs.getString(1), new ArrayList<>());
                }, sheetId);
        jdbc.query("SELECT m.pool, m.person_id, p.name, m.share FROM pool_member m JOIN person p"
                + " ON p.id = m.person_id AND p.sheet_id = m.sheet_id WHERE m.sheet_id = ? ORDER BY m.seq",
                rs -> {
                    List<PoolMember> members = pools.get(rs.getString(1));
                    if (members != null) {
                        members.add(new PoolMember(rs.getLong(2), rs.getString(3),
                                rs.getBigDecimal(4).setScale(2).toPlainString()));
                    }
                }, sheetId);
        List<Pool> out = new ArrayList<>();
        pools.forEach((name, members) -> out.add(new Pool(name, members)));
        return out;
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
        Long seq = jdbc.queryForObject("SELECT COALESCE(MAX(seq), 0) + 1 FROM pool WHERE sheet_id = ?", Long.class,
                sheetId);
        jdbc.update("INSERT INTO pool (sheet_id, name, seq) VALUES (?, ?, ?)", sheetId, name, seq);
        return new Pool(name, List.of());
    }

    /** Add a person to a pool; refused (nothing written) when the pool or person is unknown, or already a member. */
    public PoolMember addMember(String sheetId, String pool, long personId, BigDecimal share)
            throws InvalidSheetRequestException {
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
        Long seq = jdbc.queryForObject("SELECT COALESCE(MAX(seq), 0) + 1 FROM pool_member WHERE sheet_id = ?",
                Long.class, sheetId);
        jdbc.update("INSERT INTO pool_member (sheet_id, pool, person_id, share, seq) VALUES (?, ?, ?, ?, ?)", sheetId,
                pool, personId, share, seq);
        return new PoolMember(personId, name, share.setScale(2).toPlainString());
    }
}
