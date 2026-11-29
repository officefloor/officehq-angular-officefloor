package net.officefloor.hq.app.person;

/** Body of a merge of a person into another: the signed-in user and the id of the person merged into. */
public record MergeRequest(String user, Long intoId) {
}
