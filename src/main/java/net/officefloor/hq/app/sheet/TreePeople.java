package net.officefloor.hq.app.sheet;

import java.util.List;

/** The people of a whole tree for the tree export: one row each as [sheet, name, grade, due-total]. */
public record TreePeople(List<List<String>> rows) {
}
