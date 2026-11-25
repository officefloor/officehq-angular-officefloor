package net.officefloor.hq.app.sheet;

/** Validation of sheet ids taken from the path. */
final class SheetIds {
    private SheetIds() {
    }

    static String valid(String sheetId) throws InvalidSheetIdException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || id.length() > 200) {
            throw new InvalidSheetIdException("A sheet id must be 1 to 200 characters");
        }
        return id;
    }
}
