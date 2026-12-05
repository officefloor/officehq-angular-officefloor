package net.officefloor.hq.app.claim;

/** A share of a claim to give: the person (by id) and the share as typed (two decimals, more than 0.00). */
public record ShareRequest(String personId, String share) {
}
