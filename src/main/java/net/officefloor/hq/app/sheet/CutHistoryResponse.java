package net.officefloor.hq.app.sheet;

import java.util.List;

/** Each pool member's cut as it stood at the end of every period whose to-date is on or before the sheet's
 *  today (see {@link RespondWithCutHistory}). */
public record CutHistoryResponse(List<CutRow> cuts) {

    /** One member's cut at the end of one period: the pool's name, the member's key ("pool-&lt;name&gt;" for a
     *  pool as the member, else the person's id), the period's name and the cut (two decimals; "" when there
     *  was none). */
    public record CutRow(String pool, String member, String period, String cut) {
    }
}
