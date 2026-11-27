package net.officefloor.hq.app.sheet;

/** A tag used on the sheet's claims and the dues, two decimals, of the claims that count which carry it. */
public record TagDueResponse(String tag, String dueTotal) {
}
