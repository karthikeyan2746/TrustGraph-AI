package com.trustgraph.service;

import com.trustgraph.domain.Enums.*;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.entity.*;
import com.trustgraph.mapper.Mappers;
import com.trustgraph.repository.*;
import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private final WalletService walletService; private final TransactionRepository txRepo; private final NotificationRepository notifs; private final SecurityCentreService security;
    public DashboardService(WalletService walletService, TransactionRepository txRepo, NotificationRepository notifs, SecurityCentreService security) {
        this.walletService = walletService; this.txRepo = txRepo; this.notifs = notifs; this.security = security;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> customer(Long uid) {
        Wallet w = walletService.walletOf(uid);
        Instant since = Instant.now().minus(14, ChronoUnit.DAYS);
        LocalDate today = LocalDate.now(IST);
        TreeMap<LocalDate, BigDecimal> out = new TreeMap<>(), in = new TreeMap<>();
        for (int i = 13; i >= 0; i--) { out.put(today.minusDays(i), BigDecimal.ZERO); in.put(today.minusDays(i), BigDecimal.ZERO); }
        long held = 0, blocked = 0, completed = 0;
        for (Transaction t : txRepo.since(since)) {
            boolean sent = t.getSenderWallet().getId().equals(w.getId()), recv = t.getReceiverWallet().getId().equals(w.getId());
            if (!sent && !recv) continue;
            LocalDate d = t.getCreatedAt().atZone(IST).toLocalDate();
            if (sent && t.getStatus() == TxStatus.COMPLETED) { out.merge(d, t.getAmount(), BigDecimal::add); completed++; }
            if (recv && t.getStatus() == TxStatus.COMPLETED) in.merge(d, t.getAmount(), BigDecimal::add);
            if (sent && (t.getStatus() == TxStatus.REVIEW_PENDING || t.getStatus() == TxStatus.STEP_UP_REQUIRED)) held++;
            if (sent && t.getStatus() == TxStatus.BLOCKED) blocked++;
        }
        List<Map<String, Object>> daily = new ArrayList<>();
        out.forEach((d, v) -> daily.add(Map.of("date", d.toString(), "sent", v, "received", in.get(d))));
        List<TransactionDto> recent = txRepo.history(w.getId(), null, "", TxStatus.COMPLETED, PageRequest.of(0, 6, Sort.by("createdAt").descending())).map(t -> Mappers.tx(t, w.getId(), false)).getContent();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("wallet", walletService.view(uid)); m.put("recent", recent); m.put("daily", daily);
        m.put("counts", Map.of("completed14d", completed, "awaitingAction", held, "blocked14d", blocked, "unreadAlerts", notifs.countByUserIdAndAcknowledgedFalse(uid)));
        m.put("security", security.overview(uid));
        return m;
    }
}
