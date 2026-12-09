package app.filestash.platform.payment;

import app.filestash.platform.notification.NotificationService;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Customer;
import com.stripe.model.Event;
import com.stripe.net.Webhook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StripeWebhookController {

    @Value("${stripe.webhook_secret}")
    private String webhookSecret;

    @Autowired
    private NotificationService notificationService;

    @PostMapping("/webhook/stripe")
    public ResponseEntity<Void> webhook(@RequestBody String payload, @RequestHeader("Stripe-Signature") String signature) {
        Event event;
        try {
            event = Webhook.constructEvent(payload, signature, webhookSecret);
        } catch (SignatureVerificationException e) {
            return ResponseEntity.badRequest().build();
        }
        if ("customer.created".equals(event.getType())
                && event.getDataObjectDeserializer().getObject().orElse(null) instanceof Customer customer) {
            notificationService.send("New customer", "email: " + customer.getEmail() + "\nname: " + customer.getName(), 0);
        }
        return ResponseEntity.ok().build();
    }
}
