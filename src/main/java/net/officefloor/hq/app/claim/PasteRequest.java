package net.officefloor.hq.app.claim;

/** Body of a paste: the signed-in user and the pasted text, one claim per line as name,amount,date,note. */
public record PasteRequest(String user, String text) {
}
