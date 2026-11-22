package net.officefloor.hq.app.crew;

import java.util.List;

/** A crew of a sheet: its name, its lead and its members in the order added. */
public record Crew(String name, Person lead, List<Person> members) {

    /** A person of the crew: id and name. */
    public record Person(String personId, String name) {
    }
}
