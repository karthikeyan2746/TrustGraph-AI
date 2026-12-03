package com.trustgraph.config;

import com.trustgraph.beneficiary.BeneficiaryRiskService;
import com.trustgraph.domain.Enums.*;
import com.trustgraph.domain.RiskPolicy;
import com.trustgraph.entity.*;
import com.trustgraph.fraud.GraphService;
import com.trustgraph.mapper.Json;
import com.trustgraph.repository.*;
import com.trustgraph.security.Hashing;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * DEMO DATA ONLY (enabled with SEED_ENABLED=true, runs once on an empty database).
 * Creates demo users with a 30-day SIMULATED transfer history, balanced ledger entries, analysis records, a money-mule ring,
 * a flagged account and open review cases so every dashboard has real data to work with.
 */
@Component
@ConditionalOnProperty(name = "trustgraph.seed.enabled", havingValue = "true")
public class DemoDataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    record Plan(Wallet from, Wallet to, double amount, Instant at, TxStatus status, double score, List<String> indicators, boolean reported, CaseStatus caseStatus) {}

    private final UserRepository users; private final RoleRepository roles; private final WalletRepository wallets; private final BeneficiaryRepository bens;
    private final DeviceRepository devices; private final TransactionRepository txRepo; private final LedgerRepository ledger; private final FraudAnalysisRepository analyses;
    private final FraudCaseRepository cases; private final NotificationRepository notifs; private final BeneficiaryRiskProfileRepository profiles;
    private final PasswordEncoder encoder; private final BeneficiaryRiskService risk; private final GraphService graph; private final String demoPassword;
    private final Map<String, Beneficiary> benCache = new HashMap<>();

    public DemoDataSeeder(UserRepository users, RoleRepository roles, WalletRepository wallets, BeneficiaryRepository bens, DeviceRepository devices, TransactionRepository txRepo,
                          LedgerRepository ledger, FraudAnalysisRepository analyses, FraudCaseRepository cases, NotificationRepository notifs,
                          BeneficiaryRiskProfileRepository profiles, PasswordEncoder encoder, BeneficiaryRiskService risk, GraphService graph,
                          @Value("${trustgraph.seed.demo-password}") String demoPassword) {
        this.users = users; this.roles = roles; this.wallets = wallets; this.bens = bens; this.devices = devices; this.txRepo = txRepo; this.ledger = ledger; this.analyses = analyses;
        this.cases = cases; this.notifs = notifs; this.profiles = profiles; this.encoder = encoder; this.risk = risk; this.graph = graph; this.demoPassword = demoPassword;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (users.count() > 0) { log.info("Demo seed skipped: database already has users"); return; }
        boolean generated = demoPassword == null || demoPassword.isBlank();
        String pw = generated ? randomPassword() : demoPassword;
        String hash = encoder.encode(pw), locked = encoder.encode(UUID.randomUUID().toString());
        Instant created = Instant.now().minus(90, ChronoUnit.DAYS);
        Random rnd = new Random(42);

        mkUser("admin@trustgraph.demo", "Asha Admin", "ADMIN", "Coimbatore", hash, created);
        mkUser("analyst@trustgraph.demo", "Arjun Analyst", "FRAUD_ANALYST", "Coimbatore", hash, created);
        String[][] cust = {
            {"alice", "Alice Raman", "Coimbatore", "100000", "TG1000000001"}, {"bob", "Bob Krishnan", "Coimbatore", "80000", "TG1000000002"},
            {"carol", "Carol Menon", "Kochi", "60000", "TG1000000003"}, {"dev", "Dev Anand", "Chennai", "90000", "TG1000000004"},
            {"priya", "Priya Nair", "Bengaluru", "120000", "TG1000000005"}, {"vikram", "Vikram Shah", "Mumbai", "120000", "TG1000000006"},
            {"meera", "Meera Iyer", "Chennai", "120000", "TG1000000007"}, {"suresh", "Suresh Pillai", "Kochi", "120000", "TG1000000008"},
            {"anita", "Anita Das", "Kolkata", "120000", "TG1000000009"}, {"rahul", "Rahul Verma", "Delhi", "120000", "TG1000000010"}};
        Map<String, Wallet> W = new LinkedHashMap<>();
        for (String[] c : cust) {
            User u = mkUser(c[0] + "@trustgraph.demo", c[1], "CUSTOMER", c[2], hash, created);
            W.put(c[0], mkWallet(u, c[4], new BigDecimal(c[3]), created));
            mkDevice(u, "demo-device-" + c[0]);
        }
        String[][] mules = {{"m1", "Quick Remit Traders", "TG9000000001"}, {"m2", "Swift Pay Services", "TG9000000002"}, {"m3", "Lucky Trade Company", "TG9000000003"}, {"rajesh", "Rajesh Trader", "TG9000000009"}};
        for (String[] m : mules) {
            User u = mkUser(m[0] + "@mule.trustgraph.demo", m[1], "CUSTOMER", "Mumbai", locked, created.plus(60, ChronoUnit.DAYS));
            W.put(m[0], mkWallet(u, m[2], new BigDecimal("5000"), created.plus(60, ChronoUnit.DAYS)));
        }

        List<Plan> plans = new ArrayList<>();
        String[] normal = {"alice", "bob", "carol", "dev", "priya", "vikram", "meera", "suresh", "anita", "rahul"};
        for (int i = 0; i < 24; i++) plans.add(ok(W, "alice", "bob", 400 + rnd.nextInt(1600), ago(rnd, 29), rnd));
        for (int i = 0; i < 5; i++) plans.add(ok(W, "bob", "alice", 300 + rnd.nextInt(1200), ago(rnd, 29), rnd));
        for (String s : normal) {
            if (s.equals("alice")) continue;
            for (int i = 0; i < 12; i++) {
                String to = normal[rnd.nextInt(normal.length)];
                if (to.equals(s)) continue;
                plans.add(ok(W, s, to, 150 + rnd.nextInt(3200), ago(rnd, 29), rnd));
            }
        }
        // Money-mule ring: victims -> m1 (fan-in) -> m2 -> m3 -> m1 (cycle) -> rajesh; some customers reported fraud
        String[] victims = {"priya", "vikram", "meera", "suresh", "anita", "rahul"};
        for (int i = 0; i < victims.length; i++) {
            plans.add(new Plan(W.get(victims[i]), W.get("m1"), 4000 + rnd.nextInt(4500), ago(rnd, 20), TxStatus.COMPLETED, 38 + rnd.nextInt(14),
                    List.of("Newly added beneficiary", "Unusual transaction amount"), i < 3, null));
        }
        plans.add(new Plan(W.get("m1"), W.get("m2"), 14000, ago(rnd, 15), TxStatus.COMPLETED, 41, List.of("Rapid forwarding of received funds"), false, null));
        plans.add(new Plan(W.get("m2"), W.get("m3"), 9800, ago(rnd, 12), TxStatus.COMPLETED, 44, List.of("Rapid forwarding of received funds"), false, null));
        plans.add(new Plan(W.get("m3"), W.get("m1"), 6500, ago(rnd, 10), TxStatus.COMPLETED, 46, List.of("Circular transfer pattern"), false, null));
        plans.add(new Plan(W.get("m1"), W.get("rajesh"), 8000, ago(rnd, 9), TxStatus.COMPLETED, 49, List.of("Recipient linked to flagged account"), true, null));
        plans.add(new Plan(W.get("dev"), W.get("rajesh"), 45000, ago(rnd, 7), TxStatus.BLOCKED, 91, List.of("Newly added beneficiary", "Unusual transaction amount", "Previously unseen device", "Recipient has a suspicious transaction history"), false, null));
        plans.add(new Plan(W.get("carol"), W.get("m2"), 30000, ago(rnd, 5), TxStatus.BLOCKED, 84, List.of("Large transfer to newly added beneficiary", "Recipient linked to suspicious account networks"), false, null));
        plans.add(new Plan(W.get("priya"), W.get("m1"), 52000, ago(rnd, 1), TxStatus.REVIEW_PENDING, 72, List.of("Unusual transaction amount", "Recipient linked to suspicious account networks", "Policy rule: Maximum single transfer"), false, CaseStatus.OPEN));
        plans.add(new Plan(W.get("vikram"), W.get("rajesh"), 38000, ago(rnd, 1), TxStatus.REVIEW_PENDING, 66, List.of("Unusual transaction amount", "Recipient has a suspicious transaction history"), false, CaseStatus.OPEN));
        plans.add(new Plan(W.get("meera"), W.get("m3"), 25000, ago(rnd, 2), TxStatus.REVIEW_PENDING, 63, List.of("Newly added beneficiary", "Unusual transaction velocity"), false, CaseStatus.OPEN));
        plans.add(new Plan(W.get("suresh"), W.get("m2"), 33000, ago(rnd, 8), TxStatus.REJECTED, 69, List.of("Unusual transaction amount", "Recipient linked to suspicious account networks"), false, CaseStatus.REJECTED));
        plans.add(new Plan(W.get("anita"), W.get("rajesh"), 27000, ago(rnd, 11), TxStatus.REJECTED, 74, List.of("Recipient has a suspicious transaction history", "Previously unseen device"), false, CaseStatus.REJECTED));
        plans.add(new Plan(W.get("rahul"), W.get("bob"), 21000, ago(rnd, 6), TxStatus.COMPLETED, 62, List.of("Unusual transaction amount"), false, CaseStatus.APPROVED));

        plans.sort(Comparator.comparing(Plan::at));
        int n = 0;
        for (Plan p : plans) {
            BigDecimal amt = BigDecimal.valueOf(p.amount()).setScale(2);
            if (p.status() == TxStatus.COMPLETED && p.from().getBalance().compareTo(amt) < 0) continue;
            persist(p, amt, ++n);
        }
        wallets.saveAll(W.values());

        // Scenario helpers: alice already saved a (suspicious) recipient so the warning flow can be demonstrated
        addBeneficiary(W.get("alice").getUser(), W.get("rajesh"), "Rajesh T.", Instant.now().minus(10, ChronoUnit.DAYS));
        BeneficiaryRiskProfile fp = new BeneficiaryRiskProfile();
        fp.setWallet(W.get("rajesh")); fp.setFlagged(true); fp.setFlagReason("Multiple customer fraud reports (demo data)");
        profiles.save(fp);
        graph.invalidate();
        for (Wallet w : W.values()) risk.refresh(w);
        graph.invalidate();

        User alice = W.get("alice").getUser();
        notify(alice, "WELCOME", "INFO", "Welcome to TrustGraph AI", "Your simulated wallet is ready. All balances and transfers are simulated.", false);
        notify(alice, "NEW_DEVICE_LOGIN", "WARNING", "Sign-in from a new device", "We noticed a sign-in from Firefox on Linux. If this was not you, change your password.", false);
        notify(alice, "SUSPICIOUS_BENEFICIARY", "WARNING", "Risky beneficiary saved", "The beneficiary \"Rajesh T.\" has an elevated risk profile. Be careful before sending money.", false);

        log.warn("==================== TrustGraph DEMO ACCOUNTS (development only) ====================");
        log.warn(" admin@trustgraph.demo | analyst@trustgraph.demo | alice@trustgraph.demo (account TG1000000001) | bob | carol (TG1000000003) | dev ...");
        if (generated) log.warn(" Generated demo password (shown once): {}", pw); else log.warn(" Password = value of SEED_DEMO_PASSWORD");
        log.warn("======================================================================================");
    }

    private void persist(Plan p, BigDecimal amt, int n) {
        User sender = p.from().getUser();
        Beneficiary b = benCache.computeIfAbsent(sender.getId() + ">" + p.to().getId(), k -> addBeneficiary(sender, p.to(), p.to().getUser().getFullName().split(" ")[0], p.at().minus(1, ChronoUnit.DAYS)));
        Decision d = p.status() == TxStatus.COMPLETED && p.score() < 35 ? Decision.ALLOW : RiskPolicy.decide(p.score(), RiskPolicy.Thresholds.defaults());
        Transaction t = new Transaction();
        t.setReference("TXN-SEED-" + String.format("%05d", n)); t.setUser(sender); t.setIdempotencyKey("seed-" + n); t.setSenderWallet(p.from()); t.setReceiverWallet(p.to()); t.setBeneficiary(b);
        t.setAmount(amt); t.setNote("Demo transfer"); t.setStatus(p.status()); t.setIpAddress("127.0.0.1"); t.setRiskScore(BigDecimal.valueOf(p.score()).setScale(2));
        t.setRiskLevel(RiskPolicy.levelOf(d)); t.setDecision(d); t.setReportedSuspicious(p.reported()); t.setSeedData(true); t.setCreatedAt(p.at());
        if (p.status() == TxStatus.BLOCKED) t.setFailureReason("Blocked by fraud policy");
        if (p.status() == TxStatus.REJECTED) t.setFailureReason("Rejected after security review");
        if (p.status() == TxStatus.COMPLETED) t.setCompletedAt(p.at().plusSeconds(2));
        t = txRepo.save(t);

        FraudAnalysisResult r = new FraudAnalysisResult();
        r.setTransaction(t); r.setFeaturesJson("{\"seeded\":true}"); r.setFinalScore(t.getRiskScore()); r.setRiskLevel(t.getRiskLevel()); r.setDecision(d);
        r.setMlRisk(t.getRiskScore()); r.setRuleRisk(t.getRiskScore()); r.setGraphRisk(BigDecimal.ZERO); r.setIndicatorsJson(Json.write(p.indicators())); r.setContributionsJson("[]");
        r.setPolicyHitsJson("[]"); r.setThresholds("35/60/80"); r.setModelVersion("seed-data"); r.setModelStatus("SEEDED"); r.setCreatedAt(p.at());
        analyses.save(r);

        if (p.status() == TxStatus.COMPLETED) {
            p.from().setBalance(p.from().getBalance().subtract(amt)); p.to().setBalance(p.to().getBalance().add(amt));
            entry(t, p.from(), EntryType.DEBIT, amt, p.from().getBalance(), p.at()); entry(t, p.to(), EntryType.CREDIT, amt, p.to().getBalance(), p.at());
        }
        if (p.caseStatus() != null) {
            FraudCase c = new FraudCase(); c.setTransaction(t); c.setStatus(p.caseStatus()); c.setCreatedAt(p.at());
            if (p.caseStatus() != CaseStatus.OPEN) { c.setInvestigated(true); c.setInvestigatedAt(p.at().plus(1, ChronoUnit.HOURS)); c.setResolvedAt(p.at().plus(2, ChronoUnit.HOURS)); c.setResolution(p.caseStatus() == CaseStatus.APPROVED ? "Customer confirmed by phone (demo)" : "Recipient linked to flagged network (demo)"); }
            cases.save(c);
        }
    }

    private Beneficiary addBeneficiary(User owner, Wallet target, String nick, Instant at) {
        Beneficiary b = new Beneficiary(); b.setOwner(owner); b.setTargetWallet(target); b.setNickname(nick); b.setStatus("ACTIVE"); b.setCreatedAt(at);
        return bens.save(b);
    }
    private void entry(Transaction t, Wallet w, EntryType type, BigDecimal amt, BigDecimal after, Instant at) {
        LedgerEntry e = new LedgerEntry(); e.setTransaction(t); e.setWallet(w); e.setEntryType(type); e.setAmount(amt); e.setBalanceAfter(after); e.setCreatedAt(at); ledger.save(e);
    }
    private Plan ok(Map<String, Wallet> W, String from, String to, int amount, Instant at, Random rnd) {
        return new Plan(W.get(from), W.get(to), amount, at, TxStatus.COMPLETED, 3 + rnd.nextInt(24), List.of(), false, null);
    }
    private Instant ago(Random rnd, int maxDays) { return Instant.now().minus(rnd.nextInt(maxDays * 24 * 60) + 90, ChronoUnit.MINUTES); }
    private User mkUser(String email, String name, String role, String city, String hash, Instant created) {
        User u = new User(); u.setEmail(email); u.setFullName(name); u.setPasswordHash(hash); u.setRole(roles.findByName(role).orElseThrow()); u.setHomeCity(city); u.setCreatedAt(created);
        return users.save(u);
    }
    private Wallet mkWallet(User u, String acc, BigDecimal bal, Instant created) {
        Wallet w = new Wallet(); w.setUser(u); w.setAccountNumber(acc); w.setBalance(bal); w.setCreatedAt(created);
        return wallets.save(w);
    }
    private void mkDevice(User u, String deviceId) {
        Device d = new Device(); d.setUser(u); d.setFingerprintHash(Hashing.sha256Hex("dev:" + deviceId)); d.setLabel("Chrome on Windows (demo trusted device)");
        d.setFirstSeen(Instant.now().minus(80, ChronoUnit.DAYS)); d.setLastSeen(Instant.now().minus(1, ChronoUnit.DAYS)); d.setUseCount(40);
        devices.save(d);
    }
    private void notify(User u, String type, String sev, String title, String msg, boolean ack) {
        Notification n = new Notification(); n.setUser(u); n.setType(type); n.setSeverity(sev); n.setTitle(title); n.setMessage(msg); n.setAcknowledged(ack); notifs.save(n);
    }
    private static String randomPassword() {
        String a = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789"; SecureRandom r = new SecureRandom(); StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 14; i++) sb.append(a.charAt(r.nextInt(a.length())));
        return sb + "#9a";
    }
}
