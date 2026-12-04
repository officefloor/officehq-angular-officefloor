package net.officefloor.hq.app.crew;

import java.util.List;

/** A crew on a sheet: its name, its lead (person id and name) and its members in the order added. */
public record Crew(String name, long leadId, String lead, List<CrewMember> members) {
}
