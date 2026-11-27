package net.officefloor.hq.app.sheet;

import java.util.List;

/** The people of a sheet's tree, one row per person: {@code [sheet id, name, grade, due-total]}. */
public record TreePeopleResponse(List<List<String>> rows) {
}
