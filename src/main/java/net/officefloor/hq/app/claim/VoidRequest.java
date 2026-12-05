package net.officefloor.hq.app.claim;

/** The reason a claim is voided, chosen from the sheet's list of void reasons (null or blank when none). */
public record VoidRequest(String reason) {
}
