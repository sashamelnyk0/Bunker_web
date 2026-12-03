package com.bunker.game;

/** A player tried something the rules don't allow; the message is shown to that player. */
public class GameException extends RuntimeException {
    public GameException(String message) {
        super(message);
    }
}
