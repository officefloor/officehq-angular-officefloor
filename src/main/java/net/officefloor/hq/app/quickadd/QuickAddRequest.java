package net.officefloor.hq.app.quickadd;

/** Body of a quick-add: the name of the person (added with grade A when not on the sheet) and the
 *  amount of the DRAFT claim, dated the sheet's today with an empty note. */
public record QuickAddRequest(String name, String amount) {
}
