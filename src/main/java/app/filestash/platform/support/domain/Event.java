package app.filestash.platform.support.domain;

import java.time.Instant;
import java.util.List;

public record Event(Instant start, Instant end, String title, String description, String url, List<String> attendees) {}
