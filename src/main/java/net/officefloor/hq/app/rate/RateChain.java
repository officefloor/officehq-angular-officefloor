package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * A sheet's own rates, carrying the rates of its parent sheets (nearest first, up to three levels up): Rate.inForce
 * falls back to them, level by level, when none of the sheet's own is in force.
 */
public class RateChain extends ArrayList<Rate> {

    private final List<List<Rate>> inherited;

    public RateChain(Collection<Rate> own, List<List<Rate>> inherited) {
        super(own);
        this.inherited = List.copyOf(inherited);
    }

    /** The rates of each parent sheet, nearest first. */
    public List<List<Rate>> inherited() {
        return inherited;
    }
}
