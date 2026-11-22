package net.officefloor.hq.app.period;

/** Request body to paste opening balances: who is acting and the pasted lines of name,period,amount. */
public record ImportOpeningsRequest(String user, String text) {
}
