package net.officefloor.hq.app.rate;

/** Who imports, and the pasted text: one rate per line as grade,rate,from,to. */
public record ImportRatesRequest(String by, String text) {
}
