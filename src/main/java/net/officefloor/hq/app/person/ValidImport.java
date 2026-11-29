package net.officefloor.hq.app.person;

import java.util.List;

/** An import whose every line passed the person form's rules: the checked lines, in the order pasted. */
public record ValidImport(String sheetId, String user, List<ImportLine> lines) {
}
