package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a pool member before anything is written: a pool, a person or another pool, a share of at most two decimals in (0, 100]. */
public class ValidatePoolMember {

    private static final Pattern SHARE = Pattern.compile("\\d{1,3}(\\.\\d{1,2})?");
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    public void validate(@RequestBody PoolMemberRequest request, Out<PoolMemberRequest> member)
            throws InvalidSheetRequestException {
        String pool = request == null || request.pool() == null ? "" : request.pool().trim();
        if (pool.isEmpty()) {
            throw new InvalidSheetRequestException("Choose a pool.");
        }
        String memberPool = request.memberPool() == null ? "" : request.memberPool().trim();
        if (request.personId() == null && memberPool.isEmpty()) {
            throw new InvalidSheetRequestException("Choose a person or a pool.");
        }
        if (request.personId() != null && !memberPool.isEmpty()) {
            throw new InvalidSheetRequestException("Choose a person or a pool, not both.");
        }
        String share = request.share() == null ? "" : request.share().trim();
        if (!SHARE.matcher(share).matches()) {
            throw new InvalidSheetRequestException("Enter the share as a percent with at most two decimals.");
        }
        BigDecimal value = new BigDecimal(share).setScale(2);
        if (value.signum() <= 0 || value.compareTo(HUNDRED) > 0) {
            throw new InvalidSheetRequestException("A share is more than 0.00 and at most 100.00.");
        }
        member.set(new PoolMemberRequest(pool, request.personId(), value.toPlainString(),
                memberPool.isEmpty() ? null : memberPool));
    }
}
