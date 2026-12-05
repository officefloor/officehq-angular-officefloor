package net.officefloor.hq.app.claim;

/** The body of a settle: the date it is settled as of (blank or absent = now, on the sheet's today). */
public record SettleRequest(String on) {
}
