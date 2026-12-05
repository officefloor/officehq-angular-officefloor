package net.officefloor.hq.app.crew;

import java.util.List;

/** A crew: its name, its lead, and its members in the order they were added. */
public record CrewResponse(String name, Member lead, List<Member> members) implements java.io.Serializable {

    /** A person in the crew: their id and name. */
    public record Member(String personId, String name) implements java.io.Serializable {
    }
}
