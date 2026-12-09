package app.filestash.platform.support;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import app.filestash.platform.support.domain.Event;

@Repository
public class EventRepositoryImpl implements EventRepository {
	private static final String ACCOUNTS_URL = "https://accounts.zoho.com.au/oauth/v2/token";
	private static final String CALENDAR_URL = "https://calendar.zoho.com.au/api/v1/calendars/";
	private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
	private static final DateTimeFormatter ZONED = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmssXX");
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
	private static final Duration MAX_RANGE = Duration.ofDays(30);

	private final HttpClient http = HttpClient.newHttpClient();
	private String accessToken;
	private Instant accessTokenExpiry = Instant.EPOCH;

	@Value("${zoho.client.id}")
	private String clientId;

	@Value("${zoho.client.secret}")
	private String clientSecret;

	@Value("${zoho.refresh.token}")
	private String refreshToken;

	@Value("${zoho.calendar.uid}")
	private String calendarUid;

	public List<Event> findBetween(Instant from, Instant to) {
		List<Event> events = new ArrayList<>();
		ZoneId calendarZone = ZoneId.of(call("GET", calendarUid).getJSONArray("calendars").getJSONObject(0).optString("timezone", "UTC"));
		for (Instant start = from; start.isBefore(to); start = start.plus(MAX_RANGE)) {
			Instant end = start.plus(MAX_RANGE).isBefore(to) ? start.plus(MAX_RANGE) : to;
			JSONObject range = new JSONObject().put("start", UTC.format(start)).put("end", UTC.format(end));
			JSONArray items = call("GET", calendarUid + "/events?byinstance=true&range=" + encode(range)).optJSONArray("events");
			if (items == null) continue;
			for (int i = 0; i < items.length(); i++) {
				JSONObject item = items.getJSONObject(i);
				JSONObject when = item.optJSONObject("dateandtime");
				if (when == null) continue;
				if (item.optBoolean("isallday")) {
					ZoneId zone = when.has("timezone") ? ZoneId.of(when.getString("timezone")) : calendarZone;
					Instant dayStart = LocalDate.parse(when.getString("start"), DAY).atStartOfDay(zone).toInstant();
					Instant dayEnd = LocalDate.parse(when.getString("end"), DAY).atStartOfDay(zone).toInstant();
					events.add(new Event(dayStart, dayEnd.isAfter(dayStart) ? dayEnd : dayStart.plus(Duration.ofDays(1)), null, null, null, null));
				} else {
					events.add(new Event(ZonedDateTime.parse(when.getString("start"), ZONED).toInstant(), ZonedDateTime.parse(when.getString("end"), ZONED).toInstant(), null, null, null, null));
				}
			}
		}
		return events;
	}

	public void insert(Event event) {
		JSONArray attendees = new JSONArray();
		event.attendees().forEach((email) -> attendees.put(new JSONObject().put("email", email).put("attendance", 1)));
		JSONObject data = new JSONObject()
			.put("title", event.title())
			.put("description", event.description() == null ? "" : event.description())
			.put("url", event.url())
			.put("dateandtime", new JSONObject().put("start", UTC.format(event.start())).put("end", UTC.format(event.end())))
			.put("attendees", attendees)
			.put("notify_attendee", 2);
		call("POST", calendarUid + "/events?eventdata=" + encode(data));
	}

	private JSONObject call(String method, String path) {
		HttpRequest request = HttpRequest.newBuilder(URI.create(CALENDAR_URL + path))
			.header("Authorization", "Zoho-oauthtoken " + token())
			.method(method, HttpRequest.BodyPublishers.noBody())
			.build();
		HttpResponse<String> response = send(request);
		if (response.statusCode() >= 300) {
			throw new IllegalStateException("zoho calendar status=" + response.statusCode() + " body=" + response.body());
		}
		return response.body().isBlank() ? new JSONObject() : new JSONObject(response.body());
	}

	private synchronized String token() {
		if (accessToken != null && Instant.now().isBefore(accessTokenExpiry)) return accessToken;
		String form = "grant_type=refresh_token&client_id=" + encode(clientId) + "&client_secret=" + encode(clientSecret) + "&refresh_token=" + encode(refreshToken);
		HttpResponse<String> response = send(HttpRequest.newBuilder(URI.create(ACCOUNTS_URL))
			.header("Content-Type", "application/x-www-form-urlencoded")
			.POST(HttpRequest.BodyPublishers.ofString(form))
			.build());
		JSONObject json = new JSONObject(response.body());
		if (!json.has("access_token")) {
			throw new IllegalStateException("zoho token status=" + response.statusCode() + " body=" + response.body());
		}
		accessToken = json.getString("access_token");
		accessTokenExpiry = Instant.now().plusSeconds(json.optLong("expires_in", 3600) - 60);
		return accessToken;
	}

	private HttpResponse<String> send(HttpRequest request) {
		try {
			return http.send(request, HttpResponse.BodyHandlers.ofString());
		} catch (IOException | InterruptedException e) {
			throw new IllegalStateException("zoho request failed: " + e.getMessage(), e);
		}
	}

	private static String encode(Object value) {
		return URLEncoder.encode(String.valueOf(value), StandardCharsets.UTF_8);
	}
}
