package net.officefloor.hq.app.person;

/** The body of flagging a person: the reason and the until-date (yyyy-mm-dd; blank = the sheet's today). */
public record FlagRequest(String reason, String until) {
}
