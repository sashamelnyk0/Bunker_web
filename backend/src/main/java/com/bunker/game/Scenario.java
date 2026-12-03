package com.bunker.game;

import java.util.List;

/** The disaster that sends everyone underground. */
public record Scenario(String title, String description, String duration, List<String> supplies) {
}
