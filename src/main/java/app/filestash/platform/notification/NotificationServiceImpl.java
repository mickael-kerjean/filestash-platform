package app.filestash.platform.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
public class NotificationServiceImpl implements NotificationService {

    @Value("${pushover.token}")
    private String token;

    @Value("${pushover.user}")
    private String user;

    private final HttpClient client = HttpClient.newHttpClient();

    @Override
    public void send(String title, String message, int priority) {
        Map<String, String> params = new HashMap<>(Map.of(
                "token", token,
                "user", user,
                "title", title,
                "message", message.length() > 1000 ? message.substring(0, 1000) : message,
                "priority", String.valueOf(priority)
        ));
        if (priority == 2) {
            params.put("retry", "30");
            params.put("expire", "3600");
        }
        String body = params.entrySet().stream()
                .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.pushover.net/1/messages.json"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.error("notification failed: status={} body={}", response.statusCode(), response.body());
            }
        } catch (IOException | InterruptedException e) {
            log.error("notification failed: {}", e.getMessage());
        }
    }
}
