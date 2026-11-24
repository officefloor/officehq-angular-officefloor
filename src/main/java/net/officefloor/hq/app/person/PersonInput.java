package net.officefloor.hq.app.person;

import java.util.Set;

/** A validated person body: trimmed name, grade and user. */
public record PersonInput(String name, String grade, String user) {

    private static final Set<String> GRADES = Set.of("A", "B", "C");

    /** Validate the body, refusing an empty name, an unknown grade or no signed-in user. */
    public static PersonInput of(PersonRequest request) throws InvalidPersonException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (name.isEmpty()) throw new InvalidPersonException("Enter a name.");
        if (name.length() > 200) throw new InvalidPersonException("The name is too long.");
        if (!GRADES.contains(grade)) throw new InvalidPersonException("Choose a grade: A, B or C.");
        return new PersonInput(name, grade, user);
    }
}
