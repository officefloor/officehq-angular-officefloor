package net.officefloor.hq.app.person;

/** Request body to flag a person with a reason until a date (yyyy-mm-dd), and who is acting. */
public record FlagRequest(String user, String reason, String until) {
}
