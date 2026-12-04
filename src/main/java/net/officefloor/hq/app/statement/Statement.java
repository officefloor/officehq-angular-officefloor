package net.officefloor.hq.app.statement;

import net.officefloor.hq.app.person.Person;

/** A statement just taken: the person as they now are, their due-total then in cents (null when n/a) and how many of their claims counted. */
public record Statement(Person person, Long dueTotalCents, int claims) {
}
