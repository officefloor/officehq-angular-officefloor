package net.officefloor.hq.app.person;

/** Request body to merge a person into another person on the sheet ({@code intoId}), and who is acting. */
public record MergeRequest(String user, String intoId) {
}
