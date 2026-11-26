package net.officefloor.hq.app.sheet;

/** Body of flagging a person: the reason and the until-date (yyyy-MM-dd; blank: the sheet's today). */
public record FlagRequest(String reason, String until) {
}
