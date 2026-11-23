package net.officefloor.hq.app.person;

/** Whether an edit changed the person's contact from the one stored, and the contact it left
 *  (null: none). */
public record ContactChange(boolean changed, String contact) {
}
