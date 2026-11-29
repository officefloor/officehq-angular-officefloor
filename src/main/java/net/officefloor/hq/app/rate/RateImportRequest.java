package net.officefloor.hq.app.rate;

/** Body of a rate import: the signed-in user and the pasted lines of grade,rate,from,to. */
public record RateImportRequest(String user, String text) {
}
