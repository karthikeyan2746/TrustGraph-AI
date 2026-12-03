package com.trustgraph.notification;

import com.trustgraph.entity.*;
import com.trustgraph.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
    private final NotificationRepository repo;
    public NotificationService(NotificationRepository repo) { this.repo = repo; }

    /** severity: INFO | WARNING | CRITICAL */
    @Transactional
    public void notify(User user, String type, String severity, String title, String message, Long txId) {
        Notification n = new Notification();
        n.setUser(user); n.setType(type); n.setSeverity(severity); n.setTitle(title);
        n.setMessage(message.substring(0, Math.min(500, message.length()))); n.setTransactionId(txId);
        repo.save(n);
    }
}
