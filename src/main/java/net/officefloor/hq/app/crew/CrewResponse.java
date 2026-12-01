package net.officefloor.hq.app.crew;

import java.util.List;

/** A crew as the screen shows it: its name, its lead (id and name) and its members in the order they joined. */
public record CrewResponse(String name, long leadId, String lead, List<CrewMemberResponse> members) {
}
