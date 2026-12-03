package net.officefloor.hq.app.quickadd;

/** Body of a quick-add: the person's name (created with grade A when not on the sheet) and the claim's amount. */
public record QuickAddRequest(String name, String amount) {
}
