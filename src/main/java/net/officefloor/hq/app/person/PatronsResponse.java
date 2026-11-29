package net.officefloor.hq.app.person;

import java.util.List;

/** A person's patrons after naming one: the person's id and their patrons' ids, in the order named. */
public record PatronsResponse(long personId, String name, String patronName, List<Long> patronIds) {
}
