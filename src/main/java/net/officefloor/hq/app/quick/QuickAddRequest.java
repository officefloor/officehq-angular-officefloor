package net.officefloor.hq.app.quick;

/** The body of a quick-add: the person's name, the claim's amount and who makes the change. */
public record QuickAddRequest(String name, String amount, String user) {
}
