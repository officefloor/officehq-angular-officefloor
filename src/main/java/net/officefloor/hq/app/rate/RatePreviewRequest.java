package net.officefloor.hq.app.rate;

/** Body of a rate preview: the signed-in user, the grade and the candidate percent (up to two decimals). */
public record RatePreviewRequest(String user, String grade, String rate) {
}
