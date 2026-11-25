package net.officefloor.hq.app.sheet;

/** Body of a quick-add: the name of the person (added with grade A when not on the sheet) and the claim's amount. */
public record QuickAddRequest(String name, String amount) {
}
