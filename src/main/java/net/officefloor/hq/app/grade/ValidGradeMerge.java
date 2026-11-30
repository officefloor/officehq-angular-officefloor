package net.officefloor.hq.app.grade;

import java.util.List;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRequest;

/**
 * A checked merge of a grade: who merges it, the sheet, the grades, and the person-form edits to make
 * (each person with their checked edit), in list order.
 */
public record ValidGradeMerge(String user, String sheetId, String from, String into, List<Edit> edits) {

    /** One person to give the other grade, with the edit the person form would make. */
    public record Edit(Person person, PersonRequest request) {
    }
}
