package net.officefloor.hq.app.period;

/** Body of a generate of a fiscal year's monthly periods: the signed-in user and the fiscal year (yyyy). */
public record FyGenerateRequest(String user, String year) {
}
