package net.officefloor.hq.app.person;

import java.util.List;

/** A bulk hold once read and checked: the ids of the selected people and the hold's dates. */
public record ValidBulkHold(List<String> ids, ValidHold hold) {
}
