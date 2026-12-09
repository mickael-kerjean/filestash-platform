package app.filestash.platform.notification;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Component
public class InboundWatcher {

    @Value("${filestash.inbound}")
    private String url;

    @Value("${filestash.inbound.username}")
    private String username;

    @Value("${filestash.inbound.password}")
    private String password;

    @Autowired
    private NotificationService notificationService;

    private Set<String> seen = null;

    @Scheduled(initialDelay = 0, fixedDelay = 15, timeUnit = TimeUnit.MINUTES)
    public void check() {
        List<String> entries;
        try {
            entries = fetch();
        } catch (IOException e) {
            log.error("inbound fetch failed: {}", e.getMessage());
            return;
        }
        if (seen != null) {
            String fresh = entries.stream()
                    .filter(entry -> !seen.contains(entry))
                    .collect(Collectors.joining("\n\n"));
            if (!fresh.isEmpty()) {
                notificationService.send("Inbound", fresh, 0);
            }
        }
        seen = new HashSet<>(entries);
    }

    private List<String> fetch() throws IOException {
        String auth = Base64.getEncoder().encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
        String page = Jsoup.connect(url)
                .header("Authorization", "Basic " + auth)
                .maxBodySize(0)
                .execute()
                .body();
        return Arrays.stream(page.split("<hr/>"))
                .map(block -> Jsoup.parse(block).wholeText().lines()
                        .map(String::strip)
                        .filter(line -> !line.isEmpty())
                        .collect(Collectors.joining("\n")))
                .filter(entry -> !entry.isEmpty())
                .toList();
    }
}
