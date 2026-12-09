package app.filestash.platform.support;

import java.time.Instant;
import java.util.List;

import app.filestash.platform.support.domain.Event;

public interface EventRepository {
	public List<Event> findBetween(Instant from, Instant to);
	public void insert(Event event);
}
