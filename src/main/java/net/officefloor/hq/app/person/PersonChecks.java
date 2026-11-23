package net.officefloor.hq.app.person;

import java.util.Set;

/** The checks of a person's values, shared by every form that takes them. */
public final class PersonChecks {

    static final Set<String> GRADES = Set.of("A", "B", "C");

    private PersonChecks() {
    }

    /** The person's checked values (name trimmed); refuses an empty name or an unknown grade. */
    public static PersonRequest check(PersonRequest request) throws InvalidPersonException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidPersonException("Give the person a name.");
        }
        String grade = request.grade() == null ? "" : request.grade().trim();
        if (!GRADES.contains(grade)) {
            throw new InvalidPersonException("The grade must be A, B or C.");
        }
        return new PersonRequest(name, grade, request.version());
    }
}
