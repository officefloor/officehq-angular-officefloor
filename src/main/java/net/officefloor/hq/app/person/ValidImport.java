package net.officefloor.hq.app.person;

import java.util.List;

/** An import whose every line passed the person form's rules: the checked people, in the order pasted. */
public record ValidImport(String sheetId, String user, List<PersonRequest> people) {
}
