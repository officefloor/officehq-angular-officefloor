package net.officefloor.hq.app.person;

/** Request body to add or change a person: who is acting, and the person's name and grade. */
public record PersonRequest(String user, String name, String grade) {
}
