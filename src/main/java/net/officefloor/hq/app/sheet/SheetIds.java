package net.officefloor.hq.app.sheet;

/** Checks a sheet id taken from the path. */
final class SheetIds {
    private SheetIds() {
    }

    static String check(String sheetId) throws InvalidSheetException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || id.length() > 200) {
            throw new InvalidSheetException("A sheet id must be 1 to 200 characters.");
        }
        return id;
    }
}
