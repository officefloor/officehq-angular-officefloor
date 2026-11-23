package net.officefloor.hq.app.person;

/** Whether an edit recorded terms for the person, and their own terms it left in force on the sheet's
 *  today (null: none). */
public record TermsChange(boolean changed, Integer terms) {
}
