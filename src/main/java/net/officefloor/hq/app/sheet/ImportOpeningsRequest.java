package net.officefloor.hq.app.sheet;

/** Body of a paste of opening balances: lines of {@code name,period,amount}. */
public record ImportOpeningsRequest(String text) {
}
