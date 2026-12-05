package net.officefloor.hq.app.crew;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores each sheet's crews, their leads and their members, in the order they were added. */
@Repository
public class CrewRepository {

    private final JdbcTemplate jdbc;

    public CrewRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet's crews with their leads and members, in the order added (none for a sheet never used). */
    public List<CrewResponse> list(String sheetId) {
        record Head(String name, CrewResponse.Member lead) {}
        Map<Long, Head> heads = new LinkedHashMap<>();
        Map<Long, List<CrewResponse.Member>> members = new LinkedHashMap<>();
        jdbc.query("SELECT c.id, c.name, c.lead_id, p.name AS lead_name FROM crew c LEFT JOIN person p ON p.id = c.lead_id"
                + " WHERE c.sheet_id = ? ORDER BY c.id", rs -> {
                    long id = rs.getLong("id");
                    long leadId = rs.getLong("lead_id");
                    heads.put(id, new Head(rs.getString("name"), rs.wasNull() ? null
                            : new CrewResponse.Member(String.valueOf(leadId), rs.getString("lead_name"))));
                    members.put(id, new ArrayList<>());
                }, sheetId);
        jdbc.query("SELECT m.crew_id, m.person_id, p.name FROM crew_member m JOIN crew c ON c.id = m.crew_id"
                + " JOIN person p ON p.id = m.person_id WHERE c.sheet_id = ? ORDER BY m.id", rs -> {
                    List<CrewResponse.Member> list = members.get(rs.getLong("crew_id"));
                    if (list != null) {
                        list.add(new CrewResponse.Member(String.valueOf(rs.getLong("person_id")), rs.getString("name")));
                    }
                }, sheetId);
        List<CrewResponse> out = new ArrayList<>();
        heads.forEach((id, h) -> out.add(new CrewResponse(h.name(), h.lead(), members.get(id))));
        return out;
    }

    /** Adds the crew and answers its lead's name; refuses a name the sheet already has, or a lead not on the sheet. */
    public String add(String sheetId, ValidCrew crew) throws InvalidCrewException {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", sheetId);
        Integer found = jdbc.queryForObject("SELECT COUNT(*) FROM crew WHERE sheet_id = ? AND name = ?",
                Integer.class, sheetId, crew.name());
        if (found != null && found > 0) {
            throw new InvalidCrewException("\"" + crew.name() + "\" is already a crew on the sheet.");
        }
        Integer pool = jdbc.queryForObject("SELECT COUNT(*) FROM pool WHERE sheet_id = ? AND name = ?",
                Integer.class, sheetId, crew.name());
        if (pool != null && pool > 0) {
            throw new InvalidCrewException("\"" + crew.name() + "\" is already a pool on the sheet.");
        }
        String lead = personName(sheetId, crew.leadId());
        if (lead == null) throw new InvalidCrewException("Choose a lead on the sheet.");
        jdbc.update("INSERT INTO crew (sheet_id, name, lead_id) VALUES (?, ?, ?)", sheetId, crew.name(), crew.leadId());
        return lead;
    }

    /**
     * Adds the member and answers their name; refuses an unknown crew or person, the crew's lead, and a person
     * already in the crew.
     */
    public String addMember(String sheetId, ValidCrewMember member) throws InvalidCrewException {
        jdbc.queryForList("SELECT id FROM sheet WHERE id = ? FOR UPDATE", sheetId);
        List<Map<String, Object>> crew = jdbc.queryForList("SELECT id, lead_id FROM crew WHERE sheet_id = ? AND name = ?",
                sheetId, member.crew());
        if (crew.isEmpty()) throw new InvalidCrewException("There is no crew \"" + member.crew() + "\" on the sheet.");
        long crewId = ((Number) crew.get(0).get("id")).longValue();
        Number leadId = (Number) crew.get(0).get("lead_id");
        String name = personName(sheetId, member.personId());
        if (name == null) throw new InvalidCrewException("Choose a person on the sheet.");
        if (leadId != null && member.personId() == leadId.longValue()) {
            throw new InvalidCrewException(name + " is the lead of the crew \"" + member.crew() + "\".");
        }
        Integer found = jdbc.queryForObject("SELECT COUNT(*) FROM crew_member WHERE crew_id = ? AND person_id = ?",
                Integer.class, crewId, member.personId());
        if (found != null && found > 0) {
            throw new InvalidCrewException(name + " is already in the crew \"" + member.crew() + "\".");
        }
        jdbc.update("INSERT INTO crew_member (crew_id, person_id) VALUES (?, ?)", crewId, member.personId());
        return name;
    }

    private String personName(String sheetId, long personId) {
        List<String> names = jdbc.queryForList("SELECT name FROM person WHERE sheet_id = ? AND id = ?", String.class,
                sheetId, personId);
        return names.isEmpty() ? null : names.get(0);
    }
}
