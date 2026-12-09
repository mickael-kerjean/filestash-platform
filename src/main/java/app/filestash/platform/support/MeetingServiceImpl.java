package app.filestash.platform.support;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import app.filestash.platform.support.domain.Booking;
import app.filestash.platform.support.domain.Event;

@Service
public class MeetingServiceImpl implements MeetingService {
	private static final ZoneId ZONE = ZoneId.of("Australia/Sydney");
	private static final LocalTime DAY_START = LocalTime.of(7, 0);
	private static final LocalTime DAY_END = LocalTime.of(23, 30);
	private static final LocalTime[][] BREAKS = { { LocalTime.of(19, 0), LocalTime.of(20, 0) } };
	private static final Duration STEP = Duration.ofMinutes(30);
	private static final Duration DURATION = Duration.ofHours(1);
	private static final Duration NOTICE = Duration.ofHours(12);
	private static final int HORIZON_DAYS = 60;
	private static final String MEET_URL = "https://meet.filestash.app/rooms/";
	private static final Set<String> PERSONAL_DOMAINS = Set.of("gmail.com", "googlemail.com", "outlook.com", "hotmail.com", "live.com", "yahoo.com", "icloud.com", "me.com", "proton.me", "protonmail.com", "aol.com", "gmx.com");

	@Autowired
	EventRepository eventRepository;

	public List<String> getAvailability() {
		ZonedDateTime now = ZonedDateTime.now(ZONE);
		List<Event> events = eventRepository.findBetween(now.toInstant(), now.plusDays(HORIZON_DAYS).toInstant());
		List<String> slots = new ArrayList<>();
		for (LocalDate day = now.toLocalDate(); day.isBefore(now.toLocalDate().plusDays(HORIZON_DAYS)); day = day.plusDays(1)) {
			if (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY) continue;
			final LocalDate d = day;
			for (long t = DAY_START.toSecondOfDay(); t + DURATION.toSeconds() <= DAY_END.toSecondOfDay(); t += STEP.toSeconds()) {
				Instant start = ZonedDateTime.of(day, LocalTime.ofSecondOfDay(t), ZONE).toInstant();
				Instant end = start.plus(DURATION);
				if (start.isBefore(now.toInstant().plus(NOTICE))) continue;
				if (Arrays.stream(BREAKS).anyMatch((b) -> ZonedDateTime.of(d, b[0], ZONE).toInstant().isBefore(end) && ZonedDateTime.of(d, b[1], ZONE).toInstant().isAfter(start))) continue;
				if (events.stream().anyMatch((e) -> e.start().isBefore(end) && e.end().isAfter(start))) continue;
				slots.add(start.toString());
			}
		}
		return slots;
	}

	public void book(Booking booking) {
		if (booking.email() == null || !booking.email().contains("@")) {
			throw new IllegalArgumentException("Please enter a valid email");
		}
		Instant start;
		try {
			start = Instant.parse(booking.start());
		} catch (Exception e) {
			throw new IllegalArgumentException("Please pick a time");
		}
		if (!getAvailability().contains(start.toString())) {
			throw new IllegalStateException("This time is no longer available, please pick another one");
		}
		List<String> attendees = new ArrayList<>(List.of(booking.email()));
		if (booking.participants() != null) attendees.addAll(booking.participants());
		eventRepository.insert(new Event(start, start.plus(DURATION), "Filestash meeting with " + booking.email(), booking.description(), MEET_URL + room(booking.email()), attendees));
	}

	private static String room(String email) {
		String user = email.substring(0, email.indexOf('@'));
		String domain = email.substring(email.indexOf('@') + 1).toLowerCase();
		String[] labels = domain.split("\\.");
		int i = labels.length - 2;
		if (i > 0 && Set.of("co", "com", "net", "org", "gov", "edu", "ac").contains(labels[i])) i--;
		String brand = PERSONAL_DOMAINS.contains(domain) ? user : labels[Math.max(i, 0)];
		String slug = brand.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
		return slug.isEmpty() ? "filestash" : slug;
	}
}
