package net.officefloor.hq.app.person;

/** A person as the screen receives it. */
public record PersonResponse(String id, String name, String grade, long version) {
    public static PersonResponse from(Person p) {
        return new PersonResponse(Long.toString(p.id()), p.name(), p.grade(), p.version());
    }
}
