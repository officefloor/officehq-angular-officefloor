package net.officefloor.hq.app.rate;

/** Request body to set a grade's rate: who is acting, the percent (e.g. "12.50") and the from-date (blank: from the beginning of time). */
public record RateRequest(String user, String rate, String from, String to) {
}
