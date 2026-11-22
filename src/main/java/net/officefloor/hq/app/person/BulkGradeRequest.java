package net.officefloor.hq.app.person;

import java.util.List;

/** Request body to give several people a grade together: who is acting, the ids of the selected
 * people, the grade, and the date it is in force from (blank: the sheet's today). */
public record BulkGradeRequest(String user, List<String> personIds, String grade, String gradeFrom) {
}
