package app.filestash.platform.notification;

public interface NotificationService {
    void send(String title, String message, int priority);
}
