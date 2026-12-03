package com.bunker.game;

import java.util.List;

/** The disaster that sends everyone underground. {@code story} is read out in the briefing. */
public record Scenario(String title, String description, String story, String duration, List<String> supplies) {
}
