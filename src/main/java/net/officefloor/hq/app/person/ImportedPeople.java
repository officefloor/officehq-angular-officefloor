package net.officefloor.hq.app.person;

import java.util.List;

/** The checked lines of an import of people: each line's number and its checked person values. */
public record ImportedPeople(List<Line> lines) {

    /** gradeBlank: the line left the grade blank, so it takes the sheet's default grade. */
    public record Line(int number, PersonRequest person, boolean gradeBlank) {
    }
}
