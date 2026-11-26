package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a pool member: a pool name, a person or another pool, a share percent with at most two decimals, 0.01 to
 *  100.00, and optional
 *  from- and to-dates (real dates yyyy-mm-dd; a to-date before the from-date is refused). */
public class ValidatePoolMember {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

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
        LocalDate from = parse(request.from(), "Enter a from-date as yyyy-mm-dd");
        LocalDate to = parse(request.to(), "Enter a to-date as yyyy-mm-dd");
        if (from != null && to != null && to.isBefore(from)) {
            throw new InvalidPoolException("A to-date cannot be before the from-date");
        }
        member.set(new ValidPoolMember(pool, request.personId(),
                memberPool.isEmpty() ? null : memberPool, share, from, to));
    }

    private static LocalDate parse(String value, String message) throws InvalidPoolException {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidPoolException(message);
        }
    }
}
