package net.officefloor.hq.app.claim;

/** A validated share to give: the person's id and the share in hundredths of a percent. */
public record ValidShare(long personId, long shareBp) {
}
