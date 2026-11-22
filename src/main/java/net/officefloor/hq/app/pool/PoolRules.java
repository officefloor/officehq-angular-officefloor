package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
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
