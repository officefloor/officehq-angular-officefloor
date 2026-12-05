package net.officefloor.hq.app.person;

import net.officefloor.hq.app.rollup.Figures;

/**
 * A transfer just made: the person as they were on this sheet, the person as they now are on the other sheet,
 * and the other sheet's figures before they arrived.
 */
public record PersonTransferred(Person from, Person to, Figures targetBefore) {
}
