package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a pool member: a pool name, a person or another pool, and a share percent with at most two decimals, 0.01 to 100.00. */
public class ValidatePoolMember {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    public void validate(@RequestBody PoolMemberRequest request, Out<ValidPoolMember> member)
            throws InvalidPoolException {
        String pool = request == null || request.pool() == null ? "" : request.pool().trim();
        if (pool.isEmpty()) {
            throw new InvalidPoolException("Choose a pool");
        }
        String memberPool = request.memberPool() == null ? "" : request.memberPool().trim();
        if (request.personId() == null && memberPool.isEmpty()) {
            throw new InvalidPoolException("Choose a person or a pool");
        }
        if (request.personId() != null && !memberPool.isEmpty()) {
            throw new InvalidPoolException("Choose either a person or a pool");
        }
        String text = request.share() == null ? "" : request.share().trim();
        if (!text.matches("\\d{1,3}(\\.\\d{1,2})?")) {
            throw new InvalidPoolException("A share is a percent with at most two decimals");
        }
        BigDecimal share = new BigDecimal(text).setScale(2);
        if (share.signum() <= 0 || share.compareTo(HUNDRED) > 0) {
            throw new InvalidPoolException("A share is more than 0.00 and at most 100.00");
        }
        member.set(new ValidPoolMember(pool, request.personId(),
                memberPool.isEmpty() ? null : memberPool, share));
    }
}
