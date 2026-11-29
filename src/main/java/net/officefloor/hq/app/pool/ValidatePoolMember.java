package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an add of a pool member before anything is written: a signed-in user, a loaded sheet, a pool
 * and a member on it (a person not already in the pool, or another pool as checkNesting allows), and a share of at most two decimals, more
 * than 0.00 and at most 100.00, and optional from- and to-dates with the to-date not before the from-date.
 * Publishes the checked member.
 */
public class ValidatePoolMember {
    private static final int MAX_DEPTH = 3;
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("poolId") String poolId,
            @RequestBody PoolMemberRequest request, SettingRepository settings, PoolRepository repository,
            Out<ValidPoolMember> member) throws InvalidPoolException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String shareText = request == null || request.share() == null ? "" : request.share().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPoolException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPoolException("Load the sheet first.");
        }
        ViewerGuard.refuse(settings, id, by, InvalidPoolException::new);
        long pool;
        try {
            pool = Long.parseLong(poolId == null ? "" : poolId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPoolException("No such pool on this sheet.");
        }
        String poolName = repository.poolName(id, pool);
        if (poolName == null) {
            throw new InvalidPoolException("No such pool on this sheet.");
        }
        Long personId = request.memberPoolId() == null ? request.personId() : null;
        Long memberPoolId = request.memberPoolId();
        String memberName;
        if (memberPoolId != null) {
            memberName = repository.poolName(id, memberPoolId);
            if (memberName == null) {
                throw new InvalidPoolException("Choose a pool on this sheet.");
            }
            checkNesting(repository, pool, memberPoolId, memberName);
        } else {
            memberName = personId == null ? null : repository.personName(id, personId);
            if (memberName == null) {
                throw new InvalidPoolException("Choose a person on this sheet.");
            }
            if (repository.isMember(pool, personId)) {
                throw new InvalidPoolException(memberName + " is already in this pool.");
            }
        }
        if (!shareText.matches("\\d{1,3}(\\.\\d{1,2})?")) {
            throw new InvalidPoolException("Enter the share as a percent with at most two decimals.");
        }
        BigDecimal share = new BigDecimal(shareText).setScale(2);
        if (share.signum() <= 0 || share.compareTo(HUNDRED) > 0) {
            throw new InvalidPoolException("The share must be more than 0.00 and at most 100.00.");
        }
        LocalDate from = date(request.from());
        LocalDate to = date(request.to());
        if (from != null && to != null && to.isBefore(from)) {
            throw new InvalidPoolException("The membership cannot end before it starts.");
        }
        member.set(new ValidPoolMember(by, id, pool, poolName, personId, memberPoolId, memberName, share, from, to));
    }

    /** An optional date (yyyy-mm-dd): null when blank. */
    private static LocalDate date(String text) throws InvalidPoolException {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) return null;
        try {
            return LocalDate.parse(t);
        } catch (DateTimeParseException e) {
            throw new InvalidPoolException("Enter the date as yyyy-mm-dd.");
        }
    }

    /**
     * A pool member that is a pool: not the pool itself, not already in it, not a member of another pool,
     * not holding the pool through any chain, and the chain of pools at most three deep.
     */
    private static void checkNesting(PoolRepository repository, long pool, long memberPool, String memberName)
            throws InvalidPoolException {
        if (pool == memberPool) {
            throw new InvalidPoolException("A pool cannot be a member of itself.");
        }
        if (repository.isPoolMember(pool, memberPool)) {
            throw new InvalidPoolException(memberName + " is already in this pool.");
        }
        if (repository.parentPool(memberPool) != null) {
            throw new InvalidPoolException(memberName + " is already a member of another pool.");
        }
        // The pools from this one up to the pool that is a member of none.
        int above = 0;
        Set<Long> seen = new HashSet<>();
        for (Long at = pool; at != null && seen.add(at); at = repository.parentPool(at)) {
            if (at == memberPool) {
                throw new InvalidPoolException(memberName + " already contains this pool.");
            }
            above++;
        }
        if (above + height(repository, memberPool, new HashSet<>()) > MAX_DEPTH) {
            throw new InvalidPoolException("A chain of pools can be at most " + MAX_DEPTH + " deep.");
        }
    }

    /** How many pools deep the chain below a pool goes, counting the pool itself. */
    private static int height(PoolRepository repository, long pool, Set<Long> seen) {
        if (!seen.add(pool)) return 0;
        int below = 0;
        for (Long child : repository.childPools(pool)) below = Math.max(below, height(repository, child, seen));
        return 1 + below;
    }
}
