package net.officefloor.hq.app.person;

/** Request body to merge a grade into another: who is acting, the grade merged and the grade it is merged into. */
public record GradeMergeRequest(String user, String from, String into) {
}
