package net.officefloor.hq.app.sheet;

/** Checks a sheet id taken from the path. */
public final class SheetIds {
    private SheetIds() {
    }

    public static String check(String sheetId) throws InvalidSheetRequestException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || id.length() > 200) {
            throw new InvalidSheetRequestException("Enter a sheet id.");
        }
        return id;
    }
}
