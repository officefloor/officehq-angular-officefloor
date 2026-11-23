package net.officefloor.hq.app.sheet;

/** The sheet may not be cloned: the user is not a steward, no id is entered, or the other sheet is not
 *  empty (it was used before). */
public class CloneRefusedException extends Exception {

    public CloneRefusedException(String message) {
        super(message);
    }
}
