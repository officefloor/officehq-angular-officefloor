package net.officefloor.hq.app.claim;

/** Request body to change a claim's status: who is acting, the action (open, settle, void, approve or reject), a rejection's reason (typed) or a void's reason (chosen from the sheet's void reasons), and the date a settle is made as of (blank: the sheet's today). */
public record ClaimStatusRequest(String user, String action, String reason, String on) {
}
