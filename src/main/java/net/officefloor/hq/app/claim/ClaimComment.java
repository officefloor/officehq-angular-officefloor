package net.officefloor.hq.app.claim;

/** A comment on a claim: who wrote it, the sheet's today when it was written (ISO), and its text. */
public record ClaimComment(String by, String on, String text) implements java.io.Serializable {
}
