package net.officefloor.hq.app.crew;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's crews and their members. */
@Repository
public class CrewRepository {

    private final JdbcTemplate jdbc;

    public CrewRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's crews in the order added, each with its members in the order added. */
    public List<CrewResponse> list(String sheetId) {
        Map<Long, String> names = new LinkedHashMap<>();
        Map<Long, Long> leads = new LinkedHashMap<>();
        jdbc.query("SELECT id, name, lead_id FROM crew WHERE sheet_id = ? ORDER BY id", rs -> {
            names.put(rs.getLong(1), rs.getString(2));
            leads.put(rs.getLong(1), rs.getLong(3));
        }, sheetId);
        Map<Long, List<Long>> members = new LinkedHashMap<>();
        jdbc.query("SELECT crew_id, person_id FROM crew_member WHERE sheet_id = ? ORDER BY id",
                rs -> {
                    members.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(rs.getLong(2));
                }, sheetId);
        List<CrewResponse> out = new ArrayList<>();
        for (Map.Entry<Long, String> e : names.entrySet())
            out.add(new CrewResponse(e.getKey(), e.getValue(), leads.get(e.getKey()),
                    List.copyOf(members.getOrDefault(e.getKey(), List.of()))));
        return out;
    }

    public boolean has(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew WHERE sheet_id = ? AND name = ?", Integer.class,
                sheetId, name);
        return n != null && n > 0;
    }

    /** Whether there is a pool with this name on the sheet (a crew is also a pool under its name). */
    public boolean hasPool(String sheetId, String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool WHERE sheet_id = ? AND name = ?", Integer.class,
                sheetId, name);
        return n != null && n > 0;
    }

    /** The name of the crew with this id on the sheet, or null when there is none. */
    public String name(String sheetId, long crewId) {
        List<String> found = jdbc.queryForList("SELECT name FROM crew WHERE sheet_id = ? AND id = ?", String.class,
                sheetId, crewId);
        return found.isEmpty() ? null : found.get(0);
    }

    /** The lead of the crew with this id on the sheet, or null when there is none. */
    public Long lead(String sheetId, long crewId) {
        List<Long> found = jdbc.queryForList("SELECT lead_id FROM crew WHERE sheet_id = ? AND id = ?", Long.class,
                sheetId, crewId);
        return found.isEmpty() ? null : found.get(0);
    }

    public void add(String sheetId, String name, long leadId) {
        jdbc.update("INSERT INTO crew (sheet_id, name, lead_id) VALUES (?, ?, ?)", sheetId, name, leadId);
    }

    public boolean isMember(String sheetId, long crewId, long personId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM crew_member WHERE sheet_id = ? AND crew_id = ? AND person_id = ?", Integer.class,
                sheetId, crewId, personId);
        return n != null && n > 0;
    }

    public void addMember(String sheetId, long crewId, long personId) {
        jdbc.update("INSERT INTO crew_member (sheet_id, crew_id, person_id) VALUES (?, ?, ?)", sheetId, crewId,
                personId);
    }
}
