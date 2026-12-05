package net.officefloor.hq.app.claim;

import java.util.List;

/** A read bulk void: the selected claim ids and the reason to void each with (null when none). */
public record ValidBulkVoid(List<String> ids, VoidRequest reason) {
}
