package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an add of a pool member before anything is written: a signed-in user, a loaded sheet, a pool
 * and a person on it, the person not already in the pool, and a share of at most two decimals, more
 * than 0.00 and at most 100.00. Publishes the checked member.
 */
public class ValidatePoolMember {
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
        Long personId = request.personId();
        String personName = personId == null ? null : repository.personName(id, personId);
        if (personName == null) {
            throw new InvalidPoolException("Choose a person on this sheet.");
        }
        if (repository.isMember(pool, personId)) {
            throw new InvalidPoolException(personName + " is already in this pool.");
        }
        if (!shareText.matches("\\d{1,3}(\\.\\d{1,2})?")) {
            throw new InvalidPoolException("Enter the share as a percent with at most two decimals.");
        }
        BigDecimal share = new BigDecimal(shareText).setScale(2);
        if (share.signum() <= 0 || share.compareTo(HUNDRED) > 0) {
            throw new InvalidPoolException("The share must be more than 0.00 and at most 100.00.");
        }
        member.set(new ValidPoolMember(by, id, pool, poolName, personId, personName, share));
    }
}
