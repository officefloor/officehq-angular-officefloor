package net.officefloor.hq.app.sheet;

/** Body of an import of rates: lines of {@code grade,rate,from,to} (from and to may be blank or absent). */
public record ImportRatesRequest(String text) {
}
