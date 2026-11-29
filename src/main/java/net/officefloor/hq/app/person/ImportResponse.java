package net.officefloor.hq.app.person;

import java.util.List;

/**
 * An import as the screen sees it: how many people were added and how many updated, the added
 * people and the updated people, each in the order pasted.
 */
public record ImportResponse(int added, int updated, List<PersonResponse> people, List<PersonResponse> updatedPeople) {
}
