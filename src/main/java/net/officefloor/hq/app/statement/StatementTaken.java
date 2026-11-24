package net.officefloor.hq.app.statement;

import java.util.List;
import net.officefloor.hq.app.claim.Claim;

/** The response to taking a statement: the person's statement summary and their claims as now bound. */
public record StatementTaken(StatementSummary summary, List<Claim> claims) {
}
