package net.officefloor.hq.app.person;

/** Whether an edit changed the person's own terms from those the row showed, and the terms it left
 *  (null: none). */
public record TermsChange(boolean changed, Integer terms) {
}
