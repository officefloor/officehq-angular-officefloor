package net.officefloor.hq.app.template;

/** Who saves a claim template, and its name, amount and note. */
public record ClaimTemplateRequest(String by, String name, String amount, String note) {
}
