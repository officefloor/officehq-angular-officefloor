package net.officefloor.hq.app.rollup;

import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Take the sheet's figures before a change, so the change can be followed by the figures it moved. */
public class SnapshotRollup {

    public void snapshot(@Val Sheet sheet, PersonRepository people, ClaimRepository claims, RateRepository rates,
            StatementRepository statements, Out<RollupSnapshot> before) {
        before.set(RollupSnapshot.of(sheet, people, claims, rates, statements));
    }
}
