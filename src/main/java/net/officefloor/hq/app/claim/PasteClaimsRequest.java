package net.officefloor.hq.app.claim;

/** Request body to paste claims: who is acting and the pasted lines of name,amount,date,note. */
public record PasteClaimsRequest(String user, String text) {
}
