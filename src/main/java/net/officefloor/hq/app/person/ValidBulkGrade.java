package net.officefloor.hq.app.person;

import java.util.List;

/** A checked bulk grade: the people to grade, in list order (the order they were added). */
public record ValidBulkGrade(String sheetId, String user, String grade, String from, List<Person> people) {
}
