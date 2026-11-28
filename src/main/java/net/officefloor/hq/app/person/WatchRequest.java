package net.officefloor.hq.app.person;

/** Who starts ({@code on} true) or stops watching a person. */
public record WatchRequest(String by, Boolean on) {
}
