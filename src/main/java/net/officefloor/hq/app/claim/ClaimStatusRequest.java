package net.officefloor.hq.app.claim;

/** Request body to change a claim's status: who is acting, the action (open, settle, void, approve or reject) and a rejection's reason (typed) or a void's reason (chosen from the sheet's void reasons). */
public record ClaimStatusRequest(String user, String action, String reason) {
}
