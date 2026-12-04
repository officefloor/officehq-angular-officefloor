package net.officefloor.hq.app.rate;

/** Body of a rate import: lines of grade,rate,from,to (from and to may be absent or blank). */
public record RateImportRequest(String text) {
}
