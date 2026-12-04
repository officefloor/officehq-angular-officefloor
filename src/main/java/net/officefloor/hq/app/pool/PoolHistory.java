package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.hq.app.person.HoldSpan;

/**
 * The pools of a sheet as they stood at the end of a period (its to-date, on or before the sheet's today): the pools
 * and their members, the pot (two decimals; null: none) and each person's retirement and holds, with the to-date as
 * the sheet's today — from which the screen works out each member's cut at the end of that period.
 */
public record PoolHistory(String period, String date, List<Pool> pools, String pot, List<PersonState> people) {

    /** A person as it bears on their cut: retired from (yyyy-mm-dd; null: not retired) and their holds. */
    public record PersonState(long id, String retiredFrom, List<HoldSpan> holds) {
    }
}
