package net.officefloor.hq.app.sheet;

/** Body of moving a claim to another person: the id of the person of the sheet to move it to. */
public record ReassignRequest(Long personId) {
}
