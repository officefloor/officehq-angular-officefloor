package net.officefloor.hq.app.rate;

/** Body of a rate import: lines of {@code grade,rate,from,to} (the from- and to-date may be absent or blank). */
public record ImportRatesRequest(String text) {
}
