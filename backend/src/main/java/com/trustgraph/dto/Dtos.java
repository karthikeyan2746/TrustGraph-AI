package com.trustgraph.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Request/response DTOs. Entities are never exposed directly. */
public final class Dtos {
    private Dtos() {}
    public static final String NAME_RE = "^[\\p{L} .'-]{2,120}$";

    // ---------- auth ----------
    public record RegisterRequest(@NotBlank @Email @Size(max = 190) String email,
                                  @NotBlank @Pattern(regexp = NAME_RE, message = "Name may contain letters, spaces, . ' - only") String fullName,
                                  @NotBlank @Size(min = 10, max = 100) String password,
                                  @Size(max = 40) String homeCity) {}
    public record LoginRequest(@NotBlank @Size(max = 190) String email, @NotBlank @Size(max = 100) String password) {}
    public record UserDto(Long id, String email, String fullName, String role, String status, String homeCity,
                          boolean transfersDisabled, Instant createdAt, String accountNumber) {}
    public record AuthResponse(String accessToken, long expiresInSeconds, UserDto user) {}
    public record ProfileUpdateRequest(@Pattern(regexp = NAME_RE) String fullName, @Size(max = 40) String homeCity) {}
    public record PasswordChangeRequest(@NotBlank String currentPassword, @NotBlank @Size(min = 10, max = 100) String newPassword) {}
    public record SessionDto(Long id, String device, String ipAddress, Instant createdAt, Instant lastUsedAt, boolean current) {}

    // ---------- wallet ----------
    public record WalletDto(String accountNumber, String accountMasked, BigDecimal balance, BigDecimal availableBalance,
                            BigDecimal reserved, String currency, String notice) {}
    public record LedgerEntryDto(Long id, Long transactionId, String reference, String type, BigDecimal amount, BigDecimal balanceAfter, Instant createdAt) {}

    // ---------- beneficiaries ----------
    public record BeneficiaryCreateRequest(@NotBlank @Pattern(regexp = "^TG[0-9]{10}$", message = "Account number format: TG followed by 10 digits") String accountNumber,
                                           @NotBlank @Pattern(regexp = "^[\\p{L}0-9 .'_-]{1,60}$", message = "Nickname contains invalid characters") String nickname) {}
    public record BeneficiaryDto(Long id, String nickname, String displayName, String accountMasked, String status, Instant createdAt,
                                 boolean newlyAdded, String riskLevel, List<String> warnings) {}

    // ---------- transactions ----------
    public record TransferRequest(@NotNull Long beneficiaryId,
                                  @NotNull @DecimalMin(value = "1.00", message = "Minimum transfer is 1.00") @Digits(integer = 12, fraction = 2) BigDecimal amount,
                                  @Size(max = 140) @Pattern(regexp = "^[^<>]*$", message = "Note must not contain < or >") String note,
                                  @NotBlank @Size(min = 8, max = 80) @Pattern(regexp = "^[A-Za-z0-9_.-]+$") String idempotencyKey) {}
    public record StepUpRequest(@NotBlank @Pattern(regexp = "^[0-9]{6}$", message = "OTP must be 6 digits") String otp) {}
    public record TransactionDto(Long id, String reference, String direction, String counterparty, String counterpartyMasked,
                                 BigDecimal amount, String note, String status, BigDecimal riskScore, String riskLevel, String decision,
                                 String message, String failureReason, boolean duplicate, boolean simulated,
                                 Instant createdAt, Instant completedAt) {}
    public record RiskDto(Long transactionId, String reference, BigDecimal score, String level, String decision, List<String> indicators,
                          String recommendation, String modelStatus, Instant analysedAt, String notice) {}
    public record ReportTransactionRequest(@NotNull Long transactionId, @NotBlank @Size(max = 300) @Pattern(regexp = "^[^<>]*$") String reason) {}

    // ---------- security centre ----------
    public record SecurityEventDto(Long id, String type, boolean success, String ipAddress, String userAgent, Instant createdAt) {}
    public record DeviceDto(Long id, String label, Instant firstSeen, Instant lastSeen, int useCount, boolean trusted, boolean current) {}
    public record NotificationDto(Long id, String type, String severity, String title, String message, Long transactionId, boolean acknowledged, Instant createdAt) {}
    public record TransferLockRequest(boolean disabled) {}
    public record SecurityOverviewDto(String protectionStatus, boolean transfersDisabled, long recentFailedLogins, long unacknowledgedAlerts,
                                      long knownDevices, long activeSessions, List<String> recommendations) {}

    // ---------- analyst ----------
    public record NoteRequest(@NotBlank @Size(max = 1000) @Pattern(regexp = "^[^<>]*$", message = "Note must not contain < or >") String text) {}
    public record DecisionRequest(@Size(max = 300) @Pattern(regexp = "^[^<>]*$") String note) {}
    public record FlagRequest(@NotBlank @Size(max = 250) @Pattern(regexp = "^[^<>]*$") String reason) {}

    // ---------- admin ----------
    public record CreateStaffRequest(@NotBlank @Email @Size(max = 190) String email, @NotBlank @Pattern(regexp = NAME_RE) String fullName,
                                     @NotBlank @Size(min = 10, max = 100) String password, @NotBlank @Pattern(regexp = "^(FRAUD_ANALYST|ADMIN)$") String role) {}
    public record UserStatusRequest(@NotBlank @Pattern(regexp = "^(ACTIVE|DISABLED)$") String status) {}
    public record FraudConfigUpdate(@NotNull @Min(1) @Max(99) Integer medium, @NotNull @Min(2) @Max(99) Integer high, @NotNull @Min(3) @Max(100) Integer critical,
                                    @NotBlank @Pattern(regexp = "^(STEP_UP_REQUIRED|REVIEW_PENDING|BLOCKED)$") String unavailableAction,
                                    @NotNull @DecimalMin("100") BigDecimal maxTransferAmount) {}
    public record RuleUpdateRequest(@NotNull Boolean enabled, @NotNull @DecimalMin("0") BigDecimal thresholdValue,
                                    @NotBlank @Pattern(regexp = "^(STEP_UP_REQUIRED|REVIEW_PENDING|BLOCKED)$") String minAction) {}
    public record BeneficiaryLevelRequest(@NotBlank @Pattern(regexp = "^(BLOCK|UNBLOCK)$") String action, @Size(max = 250) @Pattern(regexp = "^[^<>]*$") String reason) {}
    public record AuditLogDto(Long id, String actor, String role, String action, String entityType, String entityId, String details, String ip, Instant createdAt) {}

    // ---------- graph ----------
    public record GraphNodeDto(String id, String label, String masked, double risk, String level, boolean self, List<String> reasons, Map<String, Object> details) {}
    public record GraphEdgeDto(String source, String target, BigDecimal amount, int count, boolean suspicious) {}
    public record GraphDto(List<GraphNodeDto> nodes, List<GraphEdgeDto> edges, List<Map<String, Object>> patterns) {}
}
