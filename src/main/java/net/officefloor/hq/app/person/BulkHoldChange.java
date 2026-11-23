package net.officefloor.hq.app.person;

import java.util.Set;

/** A validated bulk hold: the selected people's ids and the hold each gets. */
public record BulkHoldChange(Set<Long> personIds, HoldChange hold) {
}
