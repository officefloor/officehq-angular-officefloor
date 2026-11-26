package net.officefloor.hq.app.sheet;

import java.util.List;

/** The people found by a tree search, one line each as "sheet name (grade) due-total". */
public record TreeSearch(List<String> lines) {
}
