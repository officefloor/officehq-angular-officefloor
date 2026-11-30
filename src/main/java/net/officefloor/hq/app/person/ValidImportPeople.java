package net.officefloor.hq.app.person;

import java.util.List;

/** An import whose every line passed the person form's rules: the user trimmed, each person as the form gives it. */
public record ValidImportPeople(String user, List<PersonRequest> people) {
}
