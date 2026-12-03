package com.trustgraph.beneficiary;

import com.trustgraph.audit.AuditService;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.dto.Dtos.*;
import com.trustgraph.entity.*;
import com.trustgraph.exception.ApiException;
import com.trustgraph.mapper.Mappers;
import com.trustgraph.notification.NotificationService;
import com.trustgraph.repository.*;
import com.trustgraph.security.AuthPrincipal;
import com.trustgraph.validation.Sanitizer;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BeneficiaryService {
    private final BeneficiaryRepository repo; private final WalletRepository wallets; private final UserRepository users;
    private final BeneficiaryRiskService risk; private final AuditService audit; private final NotificationService notifications;

    public BeneficiaryService(BeneficiaryRepository repo, WalletRepository wallets, UserRepository users, BeneficiaryRiskService risk, AuditService audit, NotificationService notifications) {
        this.repo = repo; this.wallets = wallets; this.users = users; this.risk = risk; this.audit = audit; this.notifications = notifications;
    }

    @Transactional
    public BeneficiaryDto add(AuthPrincipal p, BeneficiaryCreateRequest r, String ip) {
        User owner = users.findById(p.userId()).orElseThrow();
        Wallet target = wallets.findByAccountNumber(r.accountNumber()).orElseThrow(() -> ApiException.notFound("Account"));
        if (target.getUser().getId().equals(owner.getId())) throw ApiException.badRequest("SELF_BENEFICIARY", "You cannot add your own account");
        if (!target.getUser().isActive() || !"CUSTOMER".equals(target.getUser().getRole().getName())) throw ApiException.notFound("Account");
        BeneficiaryRiskProfile prof = risk.refresh(target);
        if (prof.getRiskLevel() == BeneficiaryRiskLevel.BLOCKED) {
            audit.log(p, "BENEFICIARY_ADD_REFUSED_BLOCKED", "WALLET", target.getId(), null, ip);
            throw ApiException.forbidden("BENEFICIARY_BLOCKED", "This account cannot be added.");
        }
        Beneficiary b = repo.findByOwnerIdAndTargetWalletId(owner.getId(), target.getId()).orElse(null);
        if (b != null && "ACTIVE".equals(b.getStatus())) throw ApiException.conflict("BENEFICIARY_EXISTS", "This beneficiary is already saved");
        if (b == null) { b = new Beneficiary(); b.setOwner(owner); b.setTargetWallet(target); }
        b.setNickname(Sanitizer.clean(r.nickname())); b.setStatus("ACTIVE"); b.setCreatedAt(Instant.now());   // re-adding resets the "new beneficiary" clock
        b = repo.save(b);
        audit.log(p, "BENEFICIARY_ADDED", "BENEFICIARY", b.getId(), "level=" + prof.getRiskLevel(), ip);
        if (prof.getRiskLevel() == BeneficiaryRiskLevel.SUSPICIOUS || prof.getRiskLevel() == BeneficiaryRiskLevel.ELEVATED_RISK)
            notifications.notify(owner, "SUSPICIOUS_BENEFICIARY", "WARNING", "Risky beneficiary added",
                    "The beneficiary \"" + b.getNickname() + "\" has an elevated risk profile. Be careful before sending money.", null);
        return dto(b, prof);
    }

    @Transactional(readOnly = true)
    public List<BeneficiaryDto> list(Long userId) {
        return repo.findByOwnerIdAndStatusOrderByCreatedAtDesc(userId, "ACTIVE").stream().map(b -> dto(b, risk.ensure(b.getTargetWallet()))).toList();
    }

    @Transactional
    public BeneficiaryDto get(Long userId, Long id) {
        Beneficiary b = repo.findByIdAndOwnerId(id, userId).filter(x -> "ACTIVE".equals(x.getStatus())).orElseThrow(() -> ApiException.notFound("Beneficiary"));
        return dto(b, risk.ensure(b.getTargetWallet()));
    }

    @Transactional
    public void remove(AuthPrincipal p, Long id, String ip) {
        Beneficiary b = repo.findByIdAndOwnerId(id, p.userId()).filter(x -> "ACTIVE".equals(x.getStatus())).orElseThrow(() -> ApiException.notFound("Beneficiary"));
        b.setStatus("REMOVED"); repo.save(b);
        audit.log(p, "BENEFICIARY_REMOVED", "BENEFICIARY", id, null, ip);
    }

    private BeneficiaryDto dto(Beneficiary b, BeneficiaryRiskProfile p) {
        boolean fresh = b.getCreatedAt().isAfter(Instant.now().minus(24, ChronoUnit.HOURS));
        java.util.List<String> w = new java.util.ArrayList<>(risk.warnings(p));
        if (fresh) w.add("Recently added beneficiary: large transfers to new payees may require extra verification.");
        return new BeneficiaryDto(b.getId(), b.getNickname(), Mappers.displayName(b.getTargetWallet().getUser()), Mappers.mask(b.getTargetWallet().getAccountNumber()),
                b.getStatus(), b.getCreatedAt(), fresh, p.getRiskLevel().name(), w);
    }
}
