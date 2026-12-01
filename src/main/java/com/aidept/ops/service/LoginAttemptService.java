package com.aidept.ops.service;

import com.aidept.ops.common.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录失败限流与防暴力破解服务：
 * 同一账号或同一客户端 IP 在 15 分钟内连续失败达到 5 次，锁定 15 分钟。
 */
@Service
public class LoginAttemptService {

    public static final int MAX_ATTEMPTS = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final ConcurrentHashMap<String, AttemptRecord> userAttempts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AttemptRecord> ipAttempts = new ConcurrentHashMap<>();

    public void checkAllowed(String username, String clientIp) {
        Instant now = Instant.now();
        if (isLocked(userAttempts, normalizeUser(username), now)
                || isLocked(ipAttempts, normalizeIp(clientIp), now)) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "登录失败次数过多，请 15 分钟后再试");
        }
    }

    public void recordFailure(String username, String clientIp) {
        Instant now = Instant.now();
        incrementFailure(userAttempts, normalizeUser(username), now);
        incrementFailure(ipAttempts, normalizeIp(clientIp), now);
    }

    public void recordSuccess(String username, String clientIp) {
        userAttempts.remove(normalizeUser(username));
        ipAttempts.remove(normalizeIp(clientIp));
    }

    public void clearAll() {
        userAttempts.clear();
        ipAttempts.clear();
    }

    private boolean isLocked(ConcurrentHashMap<String, AttemptRecord> map, String key, Instant now) {
        if (key == null) {
            return false;
        }
        AttemptRecord rec = map.get(key);
        if (rec == null) {
            return false;
        }
        if (rec.lockedUntil != null && now.isBefore(rec.lockedUntil)) {
            return true;
        }
        if (rec.lockedUntil != null && !now.isBefore(rec.lockedUntil)) {
            map.remove(key, rec);
        }
        return false;
    }

    private void incrementFailure(ConcurrentHashMap<String, AttemptRecord> map, String key, Instant now) {
        if (key == null) {
            return;
        }
        map.compute(key, (k, existing) -> {
            if (existing == null || existing.windowStart.plus(LOCK_DURATION).isBefore(now)) {
                return new AttemptRecord(1, now, null);
            }
            if (existing.lockedUntil != null && now.isBefore(existing.lockedUntil)) {
                return existing;
            }
            int nextCount = existing.failures + 1;
            Instant lockUntil = nextCount >= MAX_ATTEMPTS ? now.plus(LOCK_DURATION) : null;
            return new AttemptRecord(nextCount, existing.windowStart, lockUntil);
        });
    }

    private String normalizeUser(String username) {
        if (username == null) {
            return null;
        }
        String trimmed = username.trim().toLowerCase(Locale.ROOT);
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String normalizeIp(String clientIp) {
        if (clientIp == null) {
            return null;
        }
        String trimmed = clientIp.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record AttemptRecord(int failures, Instant windowStart, Instant lockedUntil) {
    }
}
