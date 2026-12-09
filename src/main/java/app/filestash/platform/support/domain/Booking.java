package app.filestash.platform.support.domain;

import java.util.List;

public record Booking(String start, String email, String description, List<String> participants) {}
