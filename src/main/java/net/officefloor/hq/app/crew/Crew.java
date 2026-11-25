package net.officefloor.hq.app.crew;

import java.util.List;

/** A crew on a sheet: its name, its lead and its members in the order added. */
public record Crew(String name, CrewMember lead, List<CrewMember> members) {
}
