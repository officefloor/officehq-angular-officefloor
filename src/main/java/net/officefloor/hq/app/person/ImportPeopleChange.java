package net.officefloor.hq.app.person;

import java.util.List;

/** A validated import: each line's person, checked by the person form's rules, in paste order. */
public record ImportPeopleChange(List<PersonChange> people) {
}
