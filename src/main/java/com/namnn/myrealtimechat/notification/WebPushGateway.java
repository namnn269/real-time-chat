package com.namnn.myrealtimechat.notification;

import com.namnn.myrealtimechat.config.ChatProperties;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.apache.http.HttpResponse;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.stereotype.Service;

import java.security.Security;

@Service
@RequiredArgsConstructor
public class WebPushGateway {
    private final ChatProperties properties;

    @PostConstruct
    void registerSecurityProvider() {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    public PushResult send(PushSubscriptionEntity subscription, String payload) {
        try {
            PushService pushService = new PushService(
                    properties.push().publicKey(),
                    properties.push().privateKey(),
                    properties.push().subject()
            );
            Notification notification = new Notification(
                    subscription.getEndpoint(),
                    subscription.getP256dhKey(),
                    subscription.getAuthSecret(),
                    payload
            );
            HttpResponse response = pushService.send(notification);
            int status = response.getStatusLine().getStatusCode();
            return new PushResult(status >= 200 && status < 300, status == 404 || status == 410);
        } catch (Exception exception) {
            throw new IllegalStateException("Web Push provider request failed", exception);
        }
    }

    public record PushResult(boolean successful, boolean subscriptionExpired) {}
}
