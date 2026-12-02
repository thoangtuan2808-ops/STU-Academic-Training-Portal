package vn.edu.stu.portal.security;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory security store managing:
 * 1. JWT Blacklist (API-002 logout)
 * 2. Sliding Idle Timeout per JWT jti (60m SV / 30m CBNV-GV)
 * 3. Login IP Rate-Limit (<= 10 failed attempts / 60s / IP -> block 60s, 429 ERR-AUTH-003)
 * 4. OTP Rate-Limit (Cooldown 60s, <=3/15m, <=5/24h per account, <=10/15m per IP -> 429 ERR-AUTH-005)
 */
public class SessionSecurityStore {

    private static final long ONE_MINUTE_MS = 60_000L;
    private static final long FIFTEEN_MINUTES_MS = 15 * 60_000L;
    private static final long TWENTY_FOUR_HOURS_MS = 24 * 3600_000L;
    private static final int MAX_LOGIN_FAILS_PER_MINUTE = 10;

    private static volatile SessionSecurityStore instance;

    private static final class IpFailBucket {
        final Deque<Long> failTimestamps = new ArrayDeque<>();
        long blockedUntilMs = 0L;
    }

    private static final class IdleSessionEntry {
        volatile long lastActivityMs;
        final long idleTimeoutMs;
        final long absoluteExpiryMs;

        IdleSessionEntry(long nowMs, long idleTimeoutMs, long absoluteExpiryMs) {
            this.lastActivityMs = nowMs;
            this.idleTimeoutMs = idleTimeoutMs;
            this.absoluteExpiryMs = absoluteExpiryMs;
        }
    }

    private static final class OtpQuotaBucket {
        long lastSentMs = 0L;
        final Deque<Long> sentTimestamps = new ArrayDeque<>();
    }

    private final ConcurrentHashMap<String, Long> blacklistedTokens = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, IdleSessionEntry> activeSessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, IpFailBucket> loginIpBuckets = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, OtpQuotaBucket> otpAccountBuckets = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, OtpQuotaBucket> otpIpBuckets = new ConcurrentHashMap<>();

    public static SessionSecurityStore getInstance() {
        if (instance == null) {
            synchronized (SessionSecurityStore.class) {
                if (instance == null) {
                    instance = new SessionSecurityStore();
                }
            }
        }
        return instance;
    }

    // ==================== 1. JWT Blacklist (API-002) ====================
    public void blacklistToken(String jti, long absoluteExpiryEpochSec) {
        if (jti == null || jti.isBlank()) {
            return;
        }
        long expMs = absoluteExpiryEpochSec > 0
                ? absoluteExpiryEpochSec * 1000L
                : System.currentTimeMillis() + 8 * 3600_000L;
        blacklistedTokens.put(jti, expMs);
        activeSessions.remove(jti);
    }

    public boolean isBlacklisted(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        Long expMs = blacklistedTokens.get(jti);
        if (expMs == null) {
            return false;
        }
        if (System.currentTimeMillis() > expMs) {
            blacklistedTokens.remove(jti);
            return false;
        }
        return true;
    }

    // ==================== 2. Sliding Idle Session Tracking ====================
    public void registerSession(String jti, int idleTimeoutMinutes, long absoluteExpiryEpochSec) {
        if (jti == null || jti.isBlank()) {
            return;
        }
        long now = System.currentTimeMillis();
        activeSessions.put(jti, new IdleSessionEntry(now, idleTimeoutMinutes * 60_000L, absoluteExpiryEpochSec * 1000L));
    }

    /**
     * Checks whether the session has exceeded its idle window and updates lastActivity if valid.
     * Falls back to JWT initial idleExpiry if Tomcat restarted and in-memory state was cleared.
     */
    public boolean checkAndTouchIdleSession(String jti, int idleTimeoutMinutes, long jwtIdleExpiryEpochSec, long absExpiryEpochSec) {
        long now = System.currentTimeMillis();
        if (jti == null || jti.isBlank()) {
            return now <= jwtIdleExpiryEpochSec * 1000L;
        }
        IdleSessionEntry entry = activeSessions.get(jti);
        if (entry == null) {
            // Token issued before restart: validate against JWT's idleExpiry claim first
            if (now > jwtIdleExpiryEpochSec * 1000L) {
                return false;
            }
            activeSessions.put(jti, new IdleSessionEntry(now, idleTimeoutMinutes * 60_000L, absExpiryEpochSec * 1000L));
            return true;
        }
        synchronized (entry) {
            if (now - entry.lastActivityMs > entry.idleTimeoutMs || now > entry.absoluteExpiryMs) {
                activeSessions.remove(jti);
                return false;
            }
            entry.lastActivityMs = now;
            return true;
        }
    }

    // ==================== 3. Login IP Rate-Limit (<=10 fails/min -> block 60s) ====================
    public long getLoginBlockRemainingSeconds(String clientIp) {
        String ip = normalizeKey(clientIp);
        IpFailBucket bucket = loginIpBuckets.get(ip);
        if (bucket == null) {
            return 0L;
        }
        long now = System.currentTimeMillis();
        synchronized (bucket) {
            if (bucket.blockedUntilMs > now) {
                return Math.max(1L, (bucket.blockedUntilMs - now + 999L) / 1000L);
            }
            return 0L;
        }
    }

    /**
     * Records a failed login attempt for the IP. Throws 429 ERR-AUTH-003 when exceeding 10 fails/minute.
     */
    public void recordLoginFailure(String clientIp) {
        String ip = normalizeKey(clientIp);
        long now = System.currentTimeMillis();
        IpFailBucket bucket = loginIpBuckets.computeIfAbsent(ip, k -> new IpFailBucket());
        synchronized (bucket) {
            if (bucket.blockedUntilMs > now) {
                long remain = Math.max(1L, (bucket.blockedUntilMs - now + 999L) / 1000L);
                throw AppException.of(ErrorCodes.ERR_AUTH_003,
                        "Bạn đã thử đăng nhập quá nhiều lần. Vui lòng thử lại sau " + remain + " giây.");
            }
            pruneOlderThan(bucket.failTimestamps, now - ONE_MINUTE_MS);
            bucket.failTimestamps.addLast(now);
            if (bucket.failTimestamps.size() > MAX_LOGIN_FAILS_PER_MINUTE) {
                bucket.blockedUntilMs = now + ONE_MINUTE_MS;
                bucket.failTimestamps.clear();
                throw AppException.of(ErrorCodes.ERR_AUTH_003,
                        "Vượt quá 10 lần đăng nhập sai trong 1 phút từ cùng IP. Tạm chặn IP 60 giây.");
            }
        }
    }

    public void resetLoginFailures(String clientIp) {
        String ip = normalizeKey(clientIp);
        IpFailBucket bucket = loginIpBuckets.get(ip);
        if (bucket != null) {
            synchronized (bucket) {
                bucket.failTimestamps.clear();
                bucket.blockedUntilMs = 0L;
            }
        }
    }

    // ==================== 4. OTP Rate-Limit (VAL-03: 60s cooldown, <=3/15m, <=5/24h, <=10/15m/IP) ====================
    public void checkAndConsumeOtpQuota(String maTaiKhoan, String clientIp) {
        long now = System.currentTimeMillis();
        String accKey = normalizeKey(maTaiKhoan);
        String ipKey = normalizeKey(clientIp);

        OtpQuotaBucket ipBucket = otpIpBuckets.computeIfAbsent(ipKey, k -> new OtpQuotaBucket());
        synchronized (ipBucket) {
            pruneOlderThan(ipBucket.sentTimestamps, now - FIFTEEN_MINUTES_MS);
            if (ipBucket.sentTimestamps.size() >= 10) {
                throw AppException.of(ErrorCodes.ERR_AUTH_005,
                        "Địa chỉ IP đã vượt quá giới hạn 10 yêu cầu OTP trong 15 phút. Vui lòng thử lại sau.");
            }
        }

        OtpQuotaBucket accBucket = otpAccountBuckets.computeIfAbsent(accKey, k -> new OtpQuotaBucket());
        synchronized (accBucket) {
            if (accBucket.lastSentMs > 0 && (now - accBucket.lastSentMs) < ONE_MINUTE_MS) {
                long waitSec = Math.max(1L, (ONE_MINUTE_MS - (now - accBucket.lastSentMs) + 999L) / 1000L);
                throw AppException.of(ErrorCodes.ERR_AUTH_005,
                        "Vui lòng chờ " + waitSec + " giây trước khi yêu cầu gửi lại mã OTP (Cooldown 60 giây).");
            }
            pruneOlderThan(accBucket.sentTimestamps, now - TWENTY_FOUR_HOURS_MS);
            if (accBucket.sentTimestamps.size() >= 5) {
                throw AppException.of(ErrorCodes.ERR_AUTH_005,
                        "Tài khoản đã vượt quá giới hạn tối đa 5 lần gửi mã OTP trong 24 giờ.");
            }
            int last15MinCount = 0;
            for (Long ts : accBucket.sentTimestamps) {
                if (ts >= now - FIFTEEN_MINUTES_MS) {
                    last15MinCount++;
                }
            }
            if (last15MinCount >= 3) {
                throw AppException.of(ErrorCodes.ERR_AUTH_005,
                        "Tài khoản đã vượt quá giới hạn 3 lần gửi mã OTP trong 15 phút. Vui lòng chờ rồi thử lại.");
            }
            accBucket.lastSentMs = now;
            accBucket.sentTimestamps.addLast(now);
        }

        synchronized (ipBucket) {
            ipBucket.lastSentMs = now;
            ipBucket.sentTimestamps.addLast(now);
        }
    }

    // ==================== Periodic Cleanup ====================
    public void evictExpired() {
        long now = System.currentTimeMillis();
        blacklistedTokens.entrySet().removeIf(e -> e.getValue() < now);
        activeSessions.entrySet().removeIf(e -> now > e.getValue().absoluteExpiryMs
                || (now - e.getValue().lastActivityMs) > e.getValue().idleTimeoutMs);

        for (Iterator<Map.Entry<String, IpFailBucket>> it = loginIpBuckets.entrySet().iterator(); it.hasNext(); ) {
            IpFailBucket b = it.next().getValue();
            synchronized (b) {
                pruneOlderThan(b.failTimestamps, now - ONE_MINUTE_MS);
                if (b.failTimestamps.isEmpty() && b.blockedUntilMs < now) {
                    it.remove();
                }
            }
        }
        for (Iterator<Map.Entry<String, OtpQuotaBucket>> it = otpAccountBuckets.entrySet().iterator(); it.hasNext(); ) {
            OtpQuotaBucket b = it.next().getValue();
            synchronized (b) {
                pruneOlderThan(b.sentTimestamps, now - TWENTY_FOUR_HOURS_MS);
                if (b.sentTimestamps.isEmpty()) {
                    it.remove();
                }
            }
        }
        for (Iterator<Map.Entry<String, OtpQuotaBucket>> it = otpIpBuckets.entrySet().iterator(); it.hasNext(); ) {
            OtpQuotaBucket b = it.next().getValue();
            synchronized (b) {
                pruneOlderThan(b.sentTimestamps, now - FIFTEEN_MINUTES_MS);
                if (b.sentTimestamps.isEmpty()) {
                    it.remove();
                }
            }
        }
    }

    public void clearAllForTests() {
        blacklistedTokens.clear();
        activeSessions.clear();
        loginIpBuckets.clear();
        otpAccountBuckets.clear();
        otpIpBuckets.clear();
    }

    private static void pruneOlderThan(Deque<Long> deque, long cutoffMs) {
        while (!deque.isEmpty() && deque.peekFirst() < cutoffMs) {
            deque.pollFirst();
        }
    }

    private static String normalizeKey(String key) {
        return (key == null || key.isBlank()) ? "UNKNOWN" : key.trim().toUpperCase();
    }
}
