package net.officefloor.hq.app.crew;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The stored crews: per sheet, each (trimmed) name at most once, each with a lead; each person at most once per crew. */
@Service
public class CrewStore {

    private final JdbcTemplate jdbc;

    public CrewStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record Head(Long leadId, String lead) {
    }

    /** The sheet's crews in the order added, each with its lead and its members in the order added. */
    public List<Crew> list(String sheetId) {
        Map<String, Head> heads = new LinkedHashMap<>();
        Map<String, List<CrewMember>> members = new LinkedHashMap<>();
        jdbc.query("SELECT c.name, c.lead_id, p.name FROM crew c LEFT JOIN person p ON p.id = c.lead_id AND p.sheet_id = c.sheet_id"
                + " WHERE c.sheet_id = ? ORDER BY c.seq", rs -> {
                    heads.put(rs.getString(1), new Head(rs.getObject(2, Long.class), rs.getString(3) == null ? "" : rs.getString(3)));
                    members.put(rs.getString(1), new ArrayList<>());
                }, sheetId);
        jdbc.query("SELECT m.crew, m.person_id, p.name FROM crew_member m"
                + " JOIN person p ON p.id = m.person_id AND p.sheet_id = m.sheet_id WHERE m.sheet_id = ? ORDER BY m.seq",
                rs -> {
                    List<CrewMember> l = members.get(rs.getString(1));
                    if (l != null) {
                        l.add(new CrewMember(rs.getLong(2), rs.getString(3)));
                    }
                }, sheetId);
        List<Crew> out = new ArrayList<>();
        heads.forEach((name, h) -> out.add(new Crew(name, h.leadId(), h.lead(), members.get(name))));
        return out;
    }

    private String personName(String sheetId, long personId) throws InvalidSheetRequestException {
        List<String> names = jdbc.queryForList("SELECT name FROM person WHERE sheet_id = ? AND id = ?", String.class,
                sheetId, personId);
        if (names.isEmpty()) {
            throw new InvalidSheetRequestException("Choose a person on the sheet.");
        }
        return names.get(0);
    }

    /** Add a crew; refused (nothing written) when the name is already a crew or the lead is not a person of the sheet. */
    public Crew add(String sheetId, String name, long leadId) throws InvalidSheetRequestException {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM crew WHERE sheet_id = ? AND name = ?", Integer.class,
                sheetId, name);
        if (n != null && n > 0) {
            throw new InvalidSheetRequestException("\"" + name + "\" is already a crew.");
        }
        Integer pools = jdbc.queryForObject("SELECT COUNT(*) FROM pool WHERE sheet_id = ? AND name = ?", Integer.class,
                sheetId, name);
        if (pools != null && pools > 0) {
            throw new InvalidSheetRequestException("\"" + name + "\" is already a pool.");
        }
        String lead = personName(sheetId, leadId);
        Long seq = jdbc.queryForObject("SELECT COALESCE(MAX(seq), 0) + 1 FROM crew WHERE sheet_id = ?", Long.class,
                sheetId);
        jdbc.update("INSERT INTO crew (sheet_id, name, lead_id, seq) VALUES (?, ?, ?, ?)", sheetId, name, leadId, seq);
        return new Crew(name, leadId, lead, List.of());
    }

    /** Add a person to a crew; refused (nothing written) when the crew or person is unknown, the lead, or already a member. */
    public CrewMember addMember(String sheetId, String crew, long personId) throws InvalidSheetRequestException {
        List<Long> leads = jdbc.queryForList("SELECT lead_id FROM crew WHERE sheet_id = ? AND name = ?", Long.class,
                sheetId, crew);
        if (leads.isEmpty()) {
            throw new InvalidSheetRequestException("There is no crew \"" + crew + "\".");
        }
        String name = personName(sheetId, personId);
        if (leads.get(0) != null && leads.get(0) == personId) {
            throw new InvalidSheetRequestException(name + " leads crew \"" + crew + "\".");
        }
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM crew_member WHERE sheet_id = ? AND crew = ? AND person_id = ?", Integer.class,
                sheetId, crew, personId);
        if (n != null && n > 0) {
            throw new InvalidSheetRequestException(name + " is already in crew \"" + crew + "\".");
        }
        Long seq = jdbc.queryForObject("SELECT COALESCE(MAX(seq), 0) + 1 FROM crew_member WHERE sheet_id = ?",
                Long.class, sheetId);
        jdbc.update("INSERT INTO crew_member (sheet_id, crew, person_id, seq) VALUES (?, ?, ?, ?)", sheetId, crew,
                personId, seq);
        return new CrewMember(personId, name);
    }
}
