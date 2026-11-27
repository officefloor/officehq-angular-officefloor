package net.officefloor.hq.app.sheet;

/** The body of a flag on a person: its reason (required) and until date (yyyy-mm-dd). */
public record FlagRequest(String reason, String until) {
}
