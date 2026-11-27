package net.officefloor.hq.app.quick;

/** Who quick-adds, the person's name (added with grade A when not on the sheet) and the claim's amount. */
public record QuickAddRequest(String by, String name, String amount) {
}
