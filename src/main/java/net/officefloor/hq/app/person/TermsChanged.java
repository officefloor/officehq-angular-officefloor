package net.officefloor.hq.app.person;

/** Whether an edit of a person recorded any terms of their own (dated or from the beginning of time). */
public record TermsChanged(boolean changed) {
}
