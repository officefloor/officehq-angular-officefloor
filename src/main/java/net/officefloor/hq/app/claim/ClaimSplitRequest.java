package net.officefloor.hq.app.claim;

/** Request body to split a claim: who is acting and the amount split off. */
public record ClaimSplitRequest(String user, String amount) {
}
