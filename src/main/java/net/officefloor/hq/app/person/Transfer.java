package net.officefloor.hq.app.person;

import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.sheet.Sheet;

/** A transfer done: the person's name, the sheet they went to and that sheet's figures before,
 *  and the name of the person there they were merged into (null when not merged). */
public record Transfer(String name, Sheet to, RollupSnapshot toBefore, String mergedInto) {
}
