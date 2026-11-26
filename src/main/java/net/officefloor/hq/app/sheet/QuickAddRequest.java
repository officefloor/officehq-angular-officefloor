package net.officefloor.hq.app.sheet;

/** The body of a quick-add: a person's name (created with grade A when not on the sheet) and a claim amount. */
public record QuickAddRequest(String name, String amount) {
}
