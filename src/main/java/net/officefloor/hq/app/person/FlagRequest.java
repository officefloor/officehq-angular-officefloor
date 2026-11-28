package net.officefloor.hq.app.person;

/** Who flags a person, the reason, and the until-date (yyyy-mm-dd). */
public record FlagRequest(String by, String reason, String until) {
}
