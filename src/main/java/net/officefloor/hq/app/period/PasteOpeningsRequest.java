package net.officefloor.hq.app.period;

/** Who pastes, and the pasted text: one opening balance per line as name,period,amount. */
public record PasteOpeningsRequest(String by, String text) {
}
