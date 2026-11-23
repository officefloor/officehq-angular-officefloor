package net.officefloor.hq.app.claim;

/** Body of a paste of claims: lines of {@code name,amount,date,note} (the note may hold commas; the
 *  date may be blank for the sheet's today; the note may be absent). */
public record PasteClaimsRequest(String text) {
}
