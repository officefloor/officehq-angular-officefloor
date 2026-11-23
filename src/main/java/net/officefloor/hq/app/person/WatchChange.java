package net.officefloor.hq.app.person;

/** The outcome of toggling a watch: whether the signed-in user now watches the person. */
public record WatchChange(boolean watching) {
}
