package net.officefloor.hq.app.person;

/** Request body to name another person on the sheet ({@code patronId}) as a person's patron, and who is acting. */
public record PatronRequest(String user, String patronId) {
}
