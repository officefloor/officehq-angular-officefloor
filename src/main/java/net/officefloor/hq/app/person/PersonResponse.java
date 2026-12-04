package net.officefloor.hq.app.person;

/** A person as the screen shows it, with the version an edit must send back. */
public record PersonResponse(String id, String name, String grade, long version) {
    public static PersonResponse from(Person p) {
        return new PersonResponse(String.valueOf(p.id()), p.name(), p.grade(), p.version());
    }
}
