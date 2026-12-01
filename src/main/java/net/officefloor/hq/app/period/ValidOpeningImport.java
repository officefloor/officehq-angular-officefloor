package net.officefloor.hq.app.period;

import java.util.List;

/** A paste of opening balances checked for shape: the user trimmed and the lines in the order pasted. */
public record ValidOpeningImport(String user, List<OpeningLine> lines) {
}
