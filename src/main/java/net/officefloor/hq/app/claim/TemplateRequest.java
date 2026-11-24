package net.officefloor.hq.app.claim;

/** Save a claim template: its name, amount and note, by the signed-in user. */
public record TemplateRequest(String name, String amount, String note, String user) {
}
