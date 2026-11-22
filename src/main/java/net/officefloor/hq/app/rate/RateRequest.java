package net.officefloor.hq.app.rate;

/** Request body to set a grade's rate: who is acting, and the percent (e.g. "12.50"). */
public record RateRequest(String user, String rate) {
}
