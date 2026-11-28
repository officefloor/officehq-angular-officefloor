package net.officefloor.hq.app.patron;

/** One person named as another's patron: the person backed, and the person backing them. */
public record PatronResponse(long personId, long patronId) {
}
