package net.officefloor.hq.app.crew;

import java.util.List;

/** A crew on a sheet: its name, its lead (person id and name; null id and blank name when the lead has left the sheet) and its members in the order added. */
public record Crew(String name, Long leadId, String lead, List<CrewMember> members) {
}
