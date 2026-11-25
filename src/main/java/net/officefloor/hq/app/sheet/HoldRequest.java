package net.officefloor.hq.app.sheet;

/** Body of a hold change of a person: whether they are to be on hold (true) or taken off it (false). */
public record HoldRequest(Boolean held) {
}
