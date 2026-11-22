package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;

/** The checks every pool change shares. */
final class PoolRules {

    private static final Pattern SHARE = Pattern.compile("^\\d{1,3}(\\.\\d{1,2})?$");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private PoolRules() {
    }

    /** The sheet's id, once the sheet exists and the user may change it. */
    static String sheet(String sheetId, String user, SettingsRepository settings, SheetRepository sheets) throws InvalidPoolException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidPoolException("Load the sheet first");
        }
        if (user == null || user.isBlank()) {
            throw new InvalidPoolException("Sign in first");
        }
        if (settings.isViewer(id, user)) {
            throw new InvalidPoolException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidPoolException(SettingsRepository.ARCHIVED_REFUSED);
        }
        return id;
    }

    /** The longest chain of pools a sheet may have: a pool in a pool in a pool. */
    static final int MAX_DEPTH = 3;

    /**
     * Checks a pool may become a member of another: it is in no pool yet, it does not contain the other through any
     * chain (nor is it the other), and the chain from the topmost pool down to its deepest pool is at most
     * {@link #MAX_DEPTH} deep.
     */
    static void nest(String sheetId, String pool, String member, PoolRepository pools) throws InvalidPoolException {
        if (pool.equals(member)) {
            throw new InvalidPoolException("A pool cannot be a member of itself");
        }
        var parent = pools.parentOf(sheetId, member);
        if (parent.isPresent()) {
            throw new InvalidPoolException(member + " is already a member of the pool " + parent.get());
        }
        int above = 0;
        Set<String> seen = new HashSet<>();
        for (String p = pool; p != null && seen.add(p); p = pools.parentOf(sheetId, p).orElse(null)) {
            if (p.equals(member)) {
                throw new InvalidPoolException(member + " already contains " + pool);
            }
            above++;
        }
        if (above + height(sheetId, member, pools, new HashSet<>()) > MAX_DEPTH) {
            throw new InvalidPoolException("A chain of pools is at most " + MAX_DEPTH + " deep");
        }
    }

    /** How deep the chain of pools from the pool down is, the pool itself counting 1. */
    private static int height(String sheetId, String pool, PoolRepository pools, Set<String> seen) {
        if (!seen.add(pool)) {
            return 0;
        }
        int deepest = 0;
        for (String child : pools.childrenOf(sheetId, pool)) {
            deepest = Math.max(deepest, height(sheetId, child, pools, seen));
        }
        return 1 + deepest;
    }

    /** A membership's optional from- and to-dates (yyyy-mm-dd); the to-date never before the from-date. */
    static LocalDate[] dates(String rawFrom, String rawTo) throws InvalidPoolException {
        LocalDate from = date(rawFrom, "from-date");
        LocalDate to = date(rawTo, "to-date");
        if (from != null && to != null && to.isBefore(from)) {
            throw new InvalidPoolException("The to-date cannot be before the from-date");
        }
        return new LocalDate[] { from, to };
    }

    private static LocalDate date(String raw, String what) throws InvalidPoolException {
        String v = raw == null ? "" : raw.trim();
        if (v.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(v);
        } catch (DateTimeParseException e) {
            throw new InvalidPoolException("The " + what + " must be a date (yyyy-mm-dd)");
        }
    }

    /** A share percent: at most two decimals, more than 0.00 and at most 100.00. */
    static BigDecimal share(String raw) throws InvalidPoolException {
        String v = raw == null ? "" : raw.trim();
        if (!SHARE.matcher(v).matches()) {
            throw new InvalidPoolException("A share must be a percent with at most two decimals");
        }
        BigDecimal share = new BigDecimal(v);
        if (share.signum() <= 0 || share.compareTo(HUNDRED) > 0) {
            throw new InvalidPoolException("A share must be more than 0.00 and at most 100.00");
        }
        return share;
    }
}
