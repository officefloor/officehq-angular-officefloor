package net.officefloor.hq.app.claim;

/** Who shares a claim, the person (id) it is shared with, and their share (percent, two decimals). */
public record ClaimShareRequest(String by, Long personId, String share) {
}
