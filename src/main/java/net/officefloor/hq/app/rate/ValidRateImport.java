package net.officefloor.hq.app.rate;

import java.util.List;

/** A checked rate import: who imports, the sheet and each line's checked rate, in the order pasted. */
public record ValidRateImport(String user, String sheetId, List<ValidRate> rates) {
}
