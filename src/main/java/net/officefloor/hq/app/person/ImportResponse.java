package net.officefloor.hq.app.person;

import java.util.List;

/** An import as the screen sees it: how many people were added and the people, in the order pasted. */
public record ImportResponse(int added, List<PersonResponse> people) {
}
