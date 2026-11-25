package net.officefloor.hq.app.crew;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persists each sheet's crews: name, lead and members. */
@Repository
public class CrewStore {

    private final JdbcTemplate jdbc;

    public CrewStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Row(String name, CrewMember lead, List<CrewMember> members) {
    }

    /** The sheet's crews in the order added, each with its lead and its members in the order added
     *  (a person no longer on the sheet is left out). */
    public List<Crew> list(String sheetId) {
        Map<Long, Row> rows = new LinkedHashMap<>();
        jdbc.query("SELECT c.id, c.name, c.lead_id, p.name FROM crew c LEFT JOIN person p ON p.id = c.lead_id"
                + " WHERE c.sheet_id = ? ORDER BY c.id", rs -> {
                    String leadName = rs.getString(4);
                    CrewMember lead = leadName == null ? null : new CrewMember(rs.getLong(3), leadName);
                    rows.put(rs.getLong(1), new Row(rs.getString(2), lead, new ArrayList<>()));
                }, sheetId);
        jdbc.query("SELECT m.crew_id, p.id, p.name FROM crew_member m JOIN crew c ON c.id = m.crew_id"
                + " JOIN person p ON p.id = m.person_id WHERE c.sheet_id = ? ORDER BY m.id", rs -> {
                    Row r = rows.get(rs.getLong(1));
                    if (r != null) r.members().add(new CrewMember(rs.getLong(2), rs.getString(3)));
                }, sheetId);
        List<Crew> out = new ArrayList<>();
        for (Row r : rows.values()) out.add(new Crew(r.name(), r.lead(), r.members()));
        return out;
    }

    /** The crew's id on the sheet; null when there is none by that name. */
    public Long find(String sheetId, String name) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM crew WHERE sheet_id = ? AND name = ?", Long.class,
                sheetId, name);
        return ids.isEmpty() ? null : ids.get(0);
    }

    /** Add a crew; false when the sheet already has one by that name. */
    public synchronized boolean add(String sheetId, String name, long leadId, String user)
            throws InvalidCrewException {
        if (find(sheetId, name) != null) return false;
        synchronized (net.officefloor.hq.app.pool.PoolStore.CREW_NAMES) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM pool WHERE sheet_id = ? AND name = ?",
                    Integer.class, sheetId, name);
            if (n != null && n > 0) throw new InvalidCrewException(name + " is a pool.");
            jdbc.update("INSERT INTO crew (sheet_id, name, lead_id, added_by) VALUES (?, ?, ?, ?)", sheetId, name,
                    leadId, user);
        }
        return true;
    }

    /** Add a person to a crew; refused when they are its lead or already in it. */
    public synchronized void addMember(long crewId, String crewName, long personId, String personName, String user)
            throws InvalidCrewException {
        Long lead = jdbc.queryForObject("SELECT lead_id FROM crew WHERE id = ?", Long.class, crewId);
        if (lead != null && lead == personId)
            throw new InvalidCrewException(personName + " leads " + crewName + ".");
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew_member WHERE crew_id = ? AND person_id = ?",
                Integer.class, crewId, personId);
        if (n != null && n > 0) throw new InvalidCrewException(personName + " is already in " + crewName + ".");
        jdbc.update("INSERT INTO crew_member (crew_id, person_id, added_by) VALUES (?, ?, ?)", crewId, personId,
                user);
    }
}
