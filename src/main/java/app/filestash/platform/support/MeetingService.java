package app.filestash.platform.support;

import java.util.List;

import app.filestash.platform.support.domain.Booking;

public interface MeetingService {
	public List<String> getAvailability();
	public void book(Booking booking);
}
