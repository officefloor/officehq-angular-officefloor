package net.officefloor.hq.app.person;

import java.util.List;

/** The imported people, in the order of their lines, each checked by the person form's rules. */
public record ImportLines(List<PersonFields> people) {
}
