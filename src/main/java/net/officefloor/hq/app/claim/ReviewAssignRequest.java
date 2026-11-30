package net.officefloor.hq.app.claim;

/** Body of assigning a claim's review: the signed-in user and the user to assign the review to. */
public record ReviewAssignRequest(String user, String assignee) {
}
