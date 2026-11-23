package net.officefloor.hq.app.person;

/** Body of an add or edit of a person: a name and a grade (A, B or C). An edit also names the
 *  version of the person its form loaded (null on an add). */
public record PersonRequest(String name, String grade, Long version) {
}
