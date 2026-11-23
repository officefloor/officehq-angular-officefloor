package net.officefloor.hq.app.person;

/** A checked move: {@code up} true to swap with the person above, false with the one below. */
public record MoveInput(boolean up) {
}
