package net.officefloor.hq.app.person;

/** Request body to add or change a person: who is acting, and the person's name and grade, and
 * (when changing) the version of the person the form loaded. */
public record PersonRequest(String user, String name, String grade, Long version) {
}
