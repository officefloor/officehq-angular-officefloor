package net.officefloor.hq.app.sheet;

/** The body of an import of rates: lines of grade,rate,from,to (from and to may be absent or blank). */
public record ImportRatesRequest(String text) {
}
