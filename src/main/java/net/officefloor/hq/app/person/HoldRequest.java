package net.officefloor.hq.app.person;

/** Body of a hold: true to put the person on hold, false to take them off it. */
public record HoldRequest(Boolean hold) {
}
