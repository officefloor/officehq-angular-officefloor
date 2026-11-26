package net.officefloor.hq.app.sheet;

/**
 * Locks or unlocks a period of the sheet and returns the sheet; refused when the user is not a steward of the sheet,
 * the sheet has no such period, or it is already in that state. The sheet's row is locked first, so two users
 * locking at once cannot both lock it.
 */
final class PeriodLocking {
    private PeriodLocking() {
    }

    static Sheet apply(String sheetId, String periodName, String user, boolean lock, SheetAudit audit,
            SheetRepository repository) throws InvalidSheetIdException, InvalidPeriodException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        Period period = repository.find(id).periods().stream().filter(p -> p.name().equals(periodName)).findFirst()
                .orElseThrow(() -> new InvalidPeriodException("No period named " + periodName + " on this sheet"));
        if (!"steward".equals(repository.role(id, user == null ? "" : user.trim()))) {
            throw new InvalidPeriodException("Only a steward may " + (lock ? "lock" : "unlock") + " a period");
        }
        if (period.locked() == lock) {
            throw new InvalidPeriodException("Period " + period.name() + " is already " + (lock ? "locked" : "unlocked"));
        }
        repository.lockPeriod(id, period.name(), lock);
        audit.periodLocked(id, user, period.name(), lock);
        return repository.find(id);
    }
}
