package net.officefloor.hq.app.sheet;

/** The body of a paste of claims: lines of name,amount,date,note (date may be blank, note may hold commas). */
public record PasteClaimsRequest(String text) {
}
