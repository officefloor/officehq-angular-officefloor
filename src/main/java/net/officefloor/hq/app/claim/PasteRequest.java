package net.officefloor.hq.app.claim;

/** Who pastes, and the pasted text: one claim per line as name,amount,date,note. */
public record PasteRequest(String by, String text) {
}
