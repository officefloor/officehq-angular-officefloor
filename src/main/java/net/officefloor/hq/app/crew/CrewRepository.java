package net.officefloor.hq.app.crew;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Data access for a sheet's crews and their members. */
@Repository
public class CrewRepository {

    private final JdbcTemplate jdbc;

    public CrewRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's crews, in the order added, each with its lead and its members in the order added. */
    public List<Crew> list(String sheetId) {
        Map<String, Crew.Person> leads = new LinkedHashMap<>();
        Map<String, List<Crew.Person>> members = new LinkedHashMap<>();
        jdbc.query("SELECT c.name, p.id, p.name FROM crew c LEFT JOIN person p ON p.id = c.lead_person_id"
                + " WHERE c.sheet_id = ? ORDER BY c.position", rs -> {
                    String leadName = rs.getString(3);
                    leads.put(rs.getString(1), leadName == null ? new Crew.Person("", "")
                            : new Crew.Person(String.valueOf(rs.getLong(2)), leadName));
                    members.put(rs.getString(1), new ArrayList<>());
                }, sheetId);
        jdbc.query("SELECT m.crew_name, p.id, p.name FROM crew_member m JOIN person p ON p.id = m.person_id"
                + " WHERE m.sheet_id = ? ORDER BY m.position", rs -> {
                    List<Crew.Person> list = members.get(rs.getString(1));
                    if (list != null) {
                        list.add(new Crew.Person(String.valueOf(rs.getLong(2)), rs.getString(3)));
                    }
                }, sheetId);
        return leads.entrySet().stream().map(e -> new Crew(e.getKey(), e.getValue(), members.get(e.getKey()))).toList();
    }

    /** Whether the sheet has a crew of the name. */
    public boolean exists(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew WHERE sheet_id = ? AND name = ?", Integer.class, sheetId, name);
        return n != null && n > 0;
    }

    /** Whether the sheet has a pool of the name (a crew cannot take a pool's name). */
    public boolean poolExists(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool WHERE sheet_id = ? AND name = ?", Integer.class, sheetId, name);
        return n != null && n > 0;
    }

    /** The lead's person id of the sheet's crew, if the crew exists and has a lead (its lead may have left the sheet). */
    public Optional<Long> leadOf(String sheetId, String crew) {
        return jdbc.queryForList("SELECT lead_person_id FROM crew WHERE sheet_id = ? AND name = ?"
                + " AND lead_person_id IS NOT NULL", Long.class, sheetId, crew).stream().findFirst();
    }

    /** Whether the person is already a member of the sheet's crew. */
    public boolean isMember(String sheetId, String crew, long personId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew_member WHERE sheet_id = ? AND crew_name = ? AND person_id = ?",
                Integer.class, sheetId, crew, personId);
        return n != null && n > 0;
    }

    /** The name of the sheet's person of the id, if any. */
    public Optional<String> personName(String sheetId, long personId) {
        return jdbc.queryForList("SELECT name FROM person WHERE sheet_id = ? AND id = ?", String.class, sheetId, personId)
                .stream().findFirst();
    }

    /** Add a crew, after the sheet's others. */
    public void add(String sheetId, String name, long leadId) {
        jdbc.update("INSERT INTO crew (sheet_id, name, lead_person_id, position) VALUES (?, ?, ?,"
                + " (SELECT COALESCE(MAX(position), 0) + 1 FROM crew WHERE sheet_id = ?))", sheetId, name, leadId, sheetId);
    }

    /** Add a member to a crew, after its others. */
    public void addMember(String sheetId, String crew, long personId) {
        jdbc.update("INSERT INTO crew_member (sheet_id, crew_name, person_id, position) VALUES (?, ?, ?,"
                + " (SELECT COALESCE(MAX(position), 0) + 1 FROM crew_member WHERE sheet_id = ? AND crew_name = ?))",
                sheetId, crew, personId, sheetId, crew);
    }
}
