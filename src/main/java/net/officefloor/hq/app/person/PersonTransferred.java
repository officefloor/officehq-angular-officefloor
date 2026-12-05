package net.officefloor.hq.app.person;

import net.officefloor.hq.app.rollup.Figures;

/**
 * A transfer just made: the person as they were on this sheet, the person as they now are on the other sheet,
 * the other sheet's figures before they arrived, and whether
 * they were merged into a person already there ({@code to} is then that person).
 */
public record PersonTransferred(Person from, Person to, Figures targetBefore, boolean merged) {
}
