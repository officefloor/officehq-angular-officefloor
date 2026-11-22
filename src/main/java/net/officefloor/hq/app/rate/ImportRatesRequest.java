package net.officefloor.hq.app.rate;

/** Request body to import rates: who is acting and the pasted lines of grade,rate,from,to. */
public record ImportRatesRequest(String user, String text) {
}
