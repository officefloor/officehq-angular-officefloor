package net.officefloor.hq.app.crew;

import java.util.List;

/** A crew as the screen shows it: its name, its lead (id and name; null and blank once the lead has left the sheet) and its members in the order they joined. */
public record CrewResponse(String name, Long leadId, String lead, List<CrewMemberResponse> members) {
}
