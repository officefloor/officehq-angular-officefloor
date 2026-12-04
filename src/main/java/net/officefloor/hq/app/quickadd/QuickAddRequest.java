package net.officefloor.hq.app.quickadd;

/** The body of a quick-add: the person's name (found ignoring case and surrounding spaces) and the claim's amount. */
public record QuickAddRequest(String name, String amount) {
}
