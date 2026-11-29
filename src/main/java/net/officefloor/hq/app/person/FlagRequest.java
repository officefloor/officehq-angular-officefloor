package net.officefloor.hq.app.person;

/** Body of a flag of a person: the signed-in user, the reason and the until-date (yyyy-mm-dd; blank for the sheet's today). */
public record FlagRequest(String user, String reason, String until) {
}
