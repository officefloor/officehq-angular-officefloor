package net.officefloor.hq.app.crew;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's crews: a name, a lead and members. */
@Repository
public class CrewRepository {
    private final JdbcTemplate jdbc;

    public CrewRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The id of the crew of that name on the sheet (case ignored); empty when none. */
    public Optional<Long> find(String sheetId, String name) {
        return jdbc.queryForList("SELECT id FROM crew WHERE sheet_id = ? AND LOWER(name) = ?", Long.class, sheetId,
                name.toLowerCase(Locale.ROOT)).stream().findFirst();
    }

    /** Add a crew with its lead. */
    public void add(String sheetId, String name, long leadId) {
        jdbc.update("INSERT INTO crew (sheet_id, name, lead_id) VALUES (?, ?, ?)", sheetId, name, leadId);
    }

    /** Add a person as a member of the crew. */
    public void addMember(String sheetId, long crewId, long personId) {
        jdbc.update("INSERT INTO crew_member (sheet_id, crew_id, person_id) VALUES (?, ?, ?)", sheetId, crewId,
                personId);
    }

    /** The sheet's crews in the order added, each with its lead and its members in the order they joined. */
    public List<CrewResponse> list(String sheetId) {
        Map<Long, String[]> crews = new LinkedHashMap<>();
        Map<Long, Long> leads = new LinkedHashMap<>();
        jdbc.query("SELECT c.id, c.name, c.lead_id, p.name AS lead FROM crew c LEFT JOIN person p ON p.id = c.lead_id "
                + "WHERE c.sheet_id = ? ORDER BY c.id", rs -> {
                    crews.put(rs.getLong("id"), new String[] { rs.getString("name"),
                            rs.getString("lead") == null ? "" : rs.getString("lead") });
                    leads.put(rs.getLong("id"), rs.getObject("lead_id", Long.class));
                }, sheetId);
        Map<Long, List<CrewMemberResponse>> members = new LinkedHashMap<>();
        jdbc.query("SELECT m.crew_id, m.person_id, p.name FROM crew_member m JOIN person p ON p.id = m.person_id "
                + "WHERE m.sheet_id = ? ORDER BY m.id", rs -> {
                    members.computeIfAbsent(rs.getLong("crew_id"), k -> new ArrayList<>())
                            .add(new CrewMemberResponse(rs.getLong("person_id"), rs.getString("name")));
                }, sheetId);
        List<CrewResponse> out = new ArrayList<>();
        for (Map.Entry<Long, String[]> c : crews.entrySet()) {
            out.add(new CrewResponse(c.getValue()[0], leads.get(c.getKey()), c.getValue()[1],
                    members.getOrDefault(c.getKey(), List.of())));
        }
        return out;
    }
}
