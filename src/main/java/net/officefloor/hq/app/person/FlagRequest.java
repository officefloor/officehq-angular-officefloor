package net.officefloor.hq.app.person;

/** The body of flagging a person: who flags them, the reason and the until-date (yyyy-mm-dd). */
public record FlagRequest(String user, String reason, String until) {
}
