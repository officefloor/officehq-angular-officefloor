package net.officefloor.hq.app.plan;

/** The body of a plan pause or resume: paused (true to pause, false to resume) and the user. */
public record PauseRequest(Boolean paused, String user) {
}
