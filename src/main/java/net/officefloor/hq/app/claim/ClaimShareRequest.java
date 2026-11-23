package net.officefloor.hq.app.claim;

/** Request body to share a claim: who is acting, the person to share it with and their share (a percent, two decimals). */
public record ClaimShareRequest(String user, String personId, String share) {
}
