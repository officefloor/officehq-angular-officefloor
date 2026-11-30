package net.officefloor.hq.app.crew;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

/** Data access for the crews on a sheet and their members. */
@Repository
public class CrewRepository {

    private final JdbcTemplate jdbc;

    public CrewRepository(JdbcTemplate jdbc) {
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
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew WHERE sheet_id = ? AND name_key = ?",
                Integer.class, sheetId, key(name));
        return n != null && n > 0;
    }

    /** Whether the sheet has a pool with the name (compared ignoring case). */
    public boolean poolExists(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool WHERE sheet_id = ? AND name_key = ?",
                Integer.class, sheetId, key(name));
        return n != null && n > 0;
    }

    /** The person's name, or null when the sheet has no such person. */
    public String personName(String sheetId, long personId) {
        List<String> names = jdbc.queryForList("SELECT name FROM person WHERE sheet_id = ? AND id = ?", String.class,
                sheetId, personId);
        return names.isEmpty() ? null : names.get(0);
    }

    /** A crew's name and its lead's id (0 when it has no lead). */
    public record Crew(String name, long leadId) {
    }

    /** The crew's name and lead, or null when the sheet has no such crew. */
    public Crew crew(String sheetId, long crewId) {
        List<Crew> rows = jdbc.query("SELECT name, lead_id FROM crew WHERE sheet_id = ? AND id = ?",
                (rs, i) -> new Crew(rs.getString(1), rs.getLong(2)), sheetId, crewId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public boolean isMember(long crewId, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew_member WHERE crew_id = ? AND person_id = ?",
                Integer.class, crewId, personId);
        return n != null && n > 0;
    }

    public void add(String sheetId, String name, long leadId, String by) {
        jdbc.update("INSERT INTO crew (sheet_id, name, name_key, lead_id, added_by, added_on)"
                + " VALUES (?, ?, ?, ?, ?, (SELECT today FROM sheet WHERE id = ?))", sheetId, name, key(name), leadId, by, sheetId);
    }

    public void addMember(long crewId, long personId, String by) {
        jdbc.update("INSERT INTO crew_member (crew_id, person_id, added_by, added_on)"
                + " VALUES (?, ?, ?, (SELECT s.today FROM crew c JOIN sheet s ON s.id = c.sheet_id WHERE c.id = ?))",
                crewId, personId, by, crewId);
    }

    /** The crews on the sheet in the order added, each with its lead and its members in the order added. */
    public List<CrewResponse> list(String sheetId) {
        Map<Long, String[]> crews = new LinkedHashMap<>();
        Map<Long, Long> leads = new LinkedHashMap<>(); // a null value: no lead
        jdbc.query("SELECT c.id, c.name, c.lead_id, p.name FROM crew c LEFT JOIN person p ON p.id = c.lead_id"
                + " WHERE c.sheet_id = ? ORDER BY c.id", (RowCallbackHandler) rs -> {
                    String leadName = rs.getString(4);
                    crews.put(rs.getLong(1), new String[] { rs.getString(2), leadName == null ? "" : leadName });
                    long lead = rs.getLong(3);
                    leads.put(rs.getLong(1), rs.wasNull() ? null : lead);
                }, sheetId);
        Map<Long, List<CrewResponse.Member>> members = new LinkedHashMap<>();
        jdbc.query("SELECT m.crew_id, m.person_id, p.name FROM crew_member m JOIN crew c ON c.id = m.crew_id"
                + " JOIN person p ON p.id = m.person_id WHERE c.sheet_id = ? ORDER BY m.id",
                (RowCallbackHandler) rs -> {
                    members.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                            .add(new CrewResponse.Member(rs.getLong(2), rs.getString(3)));
                }, sheetId);
        List<CrewResponse> out = new ArrayList<>();
        for (Map.Entry<Long, String[]> e : crews.entrySet()) {
            out.add(new CrewResponse(e.getKey(), e.getValue()[0], leads.get(e.getKey()), e.getValue()[1],
                    members.getOrDefault(e.getKey(), List.of())));
        }
        return out;
    }
}
