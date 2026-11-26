package net.officefloor.hq.app.sheet;

import java.util.List;

/** A validated import of people, in the order of its lines, each as the person form would have it. */
public record ValidImport(List<PersonRequest> people) {
}
