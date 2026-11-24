package net.officefloor.hq.app.person;

/** Body of a flag: its reason and its until-date (yyyy-MM-dd), the last day it is in force. */
public record FlagRequest(String reason, String until) {
}
