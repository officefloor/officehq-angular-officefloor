package net.officefloor.hq.app.statement;

import net.officefloor.hq.app.person.Person;

/** A statement just cancelled: the person as they now are and the cancelled statement's due-total in cents (null when n/a). */
public record CancelledStatement(Person person, Long dueTotalCents) {
}
