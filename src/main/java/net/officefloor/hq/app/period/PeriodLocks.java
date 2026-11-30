package net.officefloor.hq.app.period;

import net.officefloor.hq.app.setting.SettingRepository;

/** The checks shared by locking and unlocking a period. */
final class PeriodLocks {
    private PeriodLocks() {
    }

    static ValidLock check(String sheetId, String periodId, CloseRequest request, PeriodRepository repository,
            SettingRepository settings, boolean lock) throws InvalidPeriodException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(),
                InvalidPeriodException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPeriodException("Sign in first.");
        }
        if (id.isEmpty() || !repository.lockSheet(id)) {
            throw new InvalidPeriodException("Load the sheet first.");
        }
        long period;
        try {
            period = Long.parseLong(periodId == null ? "" : periodId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPeriodException("That period is not on this sheet.");
        }
        Period found = repository.find(id, period)
                .orElseThrow(() -> new InvalidPeriodException("That period is not on this sheet."));
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidPeriodException("Only a steward can " + (lock ? "lock" : "unlock") + " a period.");
        }
        if (repository.isLocked(found.id()) == lock) {
            throw new InvalidPeriodException(lock ? "That period is already locked." : "That period is not locked.");
        }
        return new ValidLock(by, found, lock);
    }
}
