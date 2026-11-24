package net.officefloor.hq.app.claim;

/** The body of a paste of claims: lines of name,amount,date,note and who makes the change. */
public record PasteRequest(String text, String user) {
}
