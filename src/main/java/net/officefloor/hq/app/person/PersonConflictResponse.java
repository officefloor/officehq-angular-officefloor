package net.officefloor.hq.app.person;

/** Body of a refused edit: why, and the person as stored now. */
public record PersonConflictResponse(String message, PersonResponse person) {
}
