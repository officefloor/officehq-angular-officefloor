package net.officefloor.hq.app.sheet;

/** Checks the sheet id and the signed-in user every sheet request carries. */
final class SheetIds {
    private SheetIds() {
    }

    static String id(String sheetId) throws InvalidSheetException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || id.length() > 200) throw new InvalidSheetException("Enter a sheet id.");
        return id;
    }

    static String user(String by) throws InvalidSheetException {
        String user = by == null ? "" : by.trim();
        if (user.isEmpty()) throw new InvalidSheetException("Sign in first.");
        return user;
    }
}
