package net.officefloor.hq.app.person;

/** A person as the screen shows it. */
public record PersonResponse(String id, String name, String grade) {
    public static PersonResponse from(Person p) {
        return new PersonResponse(String.valueOf(p.id()), p.name(), p.grade());
    }
}
