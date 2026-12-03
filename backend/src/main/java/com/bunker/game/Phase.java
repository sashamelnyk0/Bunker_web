package com.bunker.game;

public enum Phase {
    /** Waiting for players to join; the host starts the game. */
    LOBBY,
    /** The story of the catastrophe, until enough players skip it or its time runs out. */
    BRIEFING,
    /** Alive players take turns revealing one more trait. */
    REVEAL,
    /** Every alive player votes for someone to leave the bunker. */
    VOTING,
    /** Alive players fit the bunker's capacity: game over. */
    FINISHED
}
