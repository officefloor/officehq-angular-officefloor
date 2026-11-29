package net.officefloor.hq.app.crew;

import java.util.List;

/**
 * A crew as the screen sees it: its name, its lead (null id and blank name when it has none) and its members
 * (besides the lead) in the order added.
 */
public record CrewResponse(long id, String name, Long leadId, String leadName, List<Member> members) {

    /** A member of a crew: the person's id and name. */
    public record Member(long personId, String name) {
    }
}
