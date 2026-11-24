package net.officefloor.hq.app.person;

import java.util.List;

/** A checked bulk hold: the selected ids and the hold's checked dates. */
public record BulkHoldInput(List<Long> personIds, HoldInput hold) {
}
