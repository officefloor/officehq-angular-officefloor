package net.officefloor.hq.app.person;

import java.util.List;

/** The checked lines of an import of people: each line's number and its checked person values. */
public record ImportedPeople(List<Line> lines) {

    public record Line(int number, PersonRequest person) {
    }
}
