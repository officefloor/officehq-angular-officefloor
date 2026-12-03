package net.officefloor.hq.app.template;

/** A claim template: its name, and the amount (two decimals) and note a claim made from it is given. */
public record ClaimTemplate(String name, String amount, String note) {
}
