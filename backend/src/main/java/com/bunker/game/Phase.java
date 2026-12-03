package com.bunker.game;

public enum Phase {
    /** Waiting for players to join; the host starts the game. */
    LOBBY,
    /** Every alive player reveals one more trait. */
    REVEAL,
    /** Every alive player votes for someone to leave the bunker. */
    VOTING,
    /** Alive players fit the bunker's capacity: game over. */
    FINISHED
}
