package app.rafiq.muslim;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

/** Receives FCM messages (foreground, and Data-only messages in the background / when the app is closed). */
public class RafiqMessagingService extends FirebaseMessagingService {
    @Override
    public void onMessageReceived(RemoteMessage message) {
        RafiqFcm.handle(this, message);
    }

    /** A new registration token invalidates the old topic subscription: subscribe again straight away. */
    @Override
    public void onNewToken(String token) {
        RafiqFcm.ensureChannel(this);
        RafiqFcm.subscribe(this); // the token itself is never stored or logged
    }
}
