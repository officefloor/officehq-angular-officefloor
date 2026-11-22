package net.officefloor.hq.app.person;

/** A validated request to start or stop watching a person. */
public record WatchChange(String sheetId, String user, boolean on) {
}
