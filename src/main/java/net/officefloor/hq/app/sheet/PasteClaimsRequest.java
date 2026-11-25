package net.officefloor.hq.app.sheet;

/** Body of a paste of claims: lines of {@code name,amount,date,note} (date blank for the sheet's today; note may
 *  hold commas or be absent). */
public record PasteClaimsRequest(String text) {
}
