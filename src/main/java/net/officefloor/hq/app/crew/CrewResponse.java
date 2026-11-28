package net.officefloor.hq.app.crew;

import java.util.List;

/** A crew: its id, name, lead (a person id) and members (person ids) in the order added. */
public record CrewResponse(long id, String name, long leadId, List<Long> memberIds) {
}
