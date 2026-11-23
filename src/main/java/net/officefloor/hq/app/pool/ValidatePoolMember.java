package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the member and refuse a missing pool or person, or a share that is not a percent with up to two
 *  decimals, more than 0.00 and at most 100.00, before anything is loaded or written,
 *  or a to-date before the from-date (both optional). */
public class ValidatePoolMember {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody PoolMemberRequest request, Out<NewPoolMember> body) throws InvalidPoolException {
        String pool = request == null || request.pool() == null ? "" : request.pool().trim();
        if (pool.isEmpty()) {
            throw new InvalidPoolException("Choose the pool.");
        }
        String memberPool = request.memberPool() == null ? "" : request.memberPool().trim();
        if (request.personId() == null && memberPool.isEmpty()) {
            throw new InvalidPoolException("Choose the person to add to the pool.");
        }
        String text = request.share() == null ? "" : request.share().trim();
        if (!text.matches("\\d{1,3}(\\.\\d{1,2})?")) {
            throw new InvalidPoolException("The share must be a percent with up to two decimals.");
        }
        BigDecimal share = new BigDecimal(text).setScale(2);
        if (share.signum() <= 0 || share.compareTo(HUNDRED) > 0) {
            throw new InvalidPoolException("The share must be more than 0.00 and at most 100.00.");
        }
        LocalDate from = parse(request.from(), "from");
        LocalDate to = parse(request.to(), "to");
        if (from != null && to != null && to.isBefore(from)) {
            throw new InvalidPoolException("The to-date cannot be before the from-date.");
        }
        body.set(new NewPoolMember(pool, memberPool.isEmpty() ? request.personId() : null, share,
                memberPool.isEmpty() ? null : memberPool, from, to));
    }

    private static LocalDate parse(String value, String which) throws InvalidPoolException {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidPoolException("The membership's " + which + "-date must be a real date (yyyy-mm-dd).");
        }
    }
}
