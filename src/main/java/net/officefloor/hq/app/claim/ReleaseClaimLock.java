package net.officefloor.hq.app.claim;

import net.officefloor.plugin.section.clazz.Parameter;

/** A saved edit releases the claim's lock; the claim goes on. */
public class ReleaseClaimLock {
    public Claim release(@Parameter Claim claim, ClaimLocks locks) {
        locks.release(claim.sheetId(), claim.id());
        return claim;
    }
}
