package com.example.be_web_admin.service.redis.impl;

import com.example.be_web_admin.model.redis.AdminAccessToken;
import com.example.be_web_admin.model.redis.AdminRefreshToken;
import com.example.be_web_admin.model.jpa.Admin;
import com.example.be_web_admin.repository.redis.AdminAccessTokenRepository;
import com.example.be_web_admin.repository.redis.AdminRefreshTokenRepository;
import com.example.be_web_admin.repository.jpa.AdminRepository;
import com.example.be_web_admin.security.jwt.user.AdminJwtTokenProvider;
import com.example.be_web_admin.service.redis.AdminTokenService;
import io.lettuce.core.RedisBusyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.Map;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.HashMap;
import com.example.be_web_admin.enums.AuthEvent;
import com.example.be_web_admin.service.jpa.impl.AuthAuditService;
// ... existing imports ...
import java.util.List;
import java.util.Map;
import java.util.Collections;

@Slf4j
@Service
public class AdminTokenServiceImpl implements AdminTokenService {

    private static final int MAX_SESSIONS_PER_ADMIN = 3;

    private final AdminAccessTokenRepository adminAccessTokenRepository;
    private final AdminRefreshTokenRepository adminRefreshTokenRepository;
    private final AdminRepository adminRepository;
    private final AdminJwtTokenProvider adminJwtTokenProvider;
    private final StringRedisTemplate redis;
    private final AuthAuditService auditService;

    public AdminTokenServiceImpl(AdminAccessTokenRepository adminAccessTokenRepository,
                                 AdminRefreshTokenRepository adminRefreshTokenRepository,
                                 AdminRepository adminRepository,
                                 AdminJwtTokenProvider adminJwtTokenProvider,
                                 StringRedisTemplate redis,
                                 AuthAuditService auditService) {
        this.adminAccessTokenRepository = adminAccessTokenRepository;
        this.adminRefreshTokenRepository = adminRefreshTokenRepository;
        this.adminRepository = adminRepository;
        this.adminJwtTokenProvider = adminJwtTokenProvider;
        this.redis = redis;
        this.auditService = auditService;
    }

    private String hashToken(String jwtToken) {
        if (jwtToken == null) return null;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(jwtToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not found", e);
        }
    }

    @Override
    public boolean addAdminAccessToken(AdminAccessToken adminAccessToken) throws RedisBusyException {
        String hashedToken = hashToken(adminAccessToken.getJwtToken());
        if (hashedToken == null) return false;

        boolean adminAccessTokenFound = findAdminAccessTokenByJwtToken(adminAccessToken.getJwtToken());
        if(!adminAccessTokenFound) {
            adminAccessToken.setJwtToken(hashedToken);
            adminAccessTokenRepository.save(adminAccessToken);
            return true;
        }
        return false;
    }

    @Override
    public boolean findAdminAccessTokenByJwtToken(String jwtToken) throws RedisBusyException {
        String hashedToken = hashToken(jwtToken);
        if (hashedToken == null) return false;

        AdminAccessToken adminAccessTokenFound = adminAccessTokenRepository
                .findAdminAccessTokenByJwtToken(hashedToken);
        return adminAccessTokenFound != null;
    }

    @Override
    public boolean addAdminRefreshToken(AdminRefreshToken adminRefreshToken) throws RedisBusyException {
        String hashedToken = hashToken(adminRefreshToken.getJwtToken());
        if (hashedToken == null) return false;

        boolean adminRefreshTokenFound = findAdminRefreshTokenByJwtToken(adminRefreshToken.getJwtToken());
        if(!adminRefreshTokenFound) {
            adminRefreshToken.setJwtToken(hashedToken);
            adminRefreshTokenRepository.save(adminRefreshToken);
            return true;
        }
        return false;
    }

    @Override
    public boolean findAdminRefreshTokenByJwtToken(String jwtToken) throws RedisBusyException {
        String hashedToken = hashToken(jwtToken);
        if (hashedToken == null) return false;

        AdminRefreshToken adminRefreshToken = adminRefreshTokenRepository
                .findAdminRefreshTokenByJwtToken(hashedToken);
        return adminRefreshToken != null;
    }

    @Override
    public boolean removeAdminRefreshTokenByJwtToken(String jwtToken) throws RedisBusyException {
        if (jwtToken == null || !acquireRefreshConsumptionLock(jwtToken)) {
            return false;
        }

        String hashedToken = hashToken(jwtToken);
        AdminRefreshToken adminRefreshTokenFound = adminRefreshTokenRepository
                .findAdminRefreshTokenByJwtToken(hashedToken);
        if (adminRefreshTokenFound != null) {
            adminRefreshTokenRepository.delete(adminRefreshTokenFound);
            log.info("Refresh token revoked for adminId: {}", adminRefreshTokenFound.getAdminId());
            auditService.log(adminRefreshTokenFound.getAdminId(), AuthEvent.LOGOUT, true, "N/A", "N/A", "Refresh token revoked via token rotation/logout");
            return true;
        }
        return false;
    }

    private boolean acquireRefreshConsumptionLock(String jwtToken) {
        String hashedToken = hashToken(jwtToken);
        if (hashedToken == null) return false;

        String key = "refresh:consumed:" + hashedToken;
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, "1", Duration.ofDays(30)));
    }

    @Override
    public boolean removeAdminAccessTokenByJwtToken(String jwtToken) throws RedisBusyException {
        String hashedToken = hashToken(jwtToken);
        if (hashedToken == null) return false;

        AdminAccessToken adminAccessTokenFound = adminAccessTokenRepository
                .findAdminAccessTokenByJwtToken(hashedToken);
        if(adminAccessTokenFound != null) {
            adminAccessTokenRepository.delete(adminAccessTokenFound);
            return true;
        }
        return false;
    }

    @Override
    public Map<String, Object> createTokenAdmin(Long adminId) throws RedisBusyException {
        Map<String, Object> dataResult = new HashMap<>();

        Admin adminFound = adminRepository.findAdminByAdminId(adminId);

        if(adminFound != null) {
            // Enforcement of session limit per admin
            limitConcurrentSessions(adminId);

            String accessToken = adminJwtTokenProvider.generateAccessToken(adminId);
            String refreshToken = adminJwtTokenProvider.generateRefreshToken(adminId);
            LocalDateTime now = LocalDateTime.now();
            Long sessionId = System.currentTimeMillis(); // Simple unique session ID

            AdminAccessToken adminAccessToken = new AdminAccessToken();
            adminAccessToken.setJwtToken(accessToken);
            adminAccessToken.setAdminId(adminId);
            adminAccessToken.setDateLogin(now);
            adminAccessToken.setSessionId(sessionId);

            if (addAdminAccessToken(adminAccessToken)) {
                AdminRefreshToken adminRefreshToken = new AdminRefreshToken();
                adminRefreshToken.setJwtToken(refreshToken);
                adminRefreshToken.setAdminId(adminId);
                adminRefreshToken.setDateLogin(now);
                adminRefreshToken.setSessionId(sessionId);

                if (addAdminRefreshToken(adminRefreshToken)) {
                    log.info("New session created for adminId: {}. Concurrent sessions managed.", adminId);
                    auditService.log(adminId, AuthEvent.LOGIN_OK, true, "N/A", "N/A", "New session created via token issuance");
                    dataResult.put("adminId", adminFound.getAdminId());
                    dataResult.put("accessToken", accessToken);
                    dataResult.put("refreshToken", refreshToken);
                }
            }
        }
        return dataResult;
    }

    private void limitConcurrentSessions(Long adminId) {
        try {
            List<AdminRefreshToken> refreshTokens = adminRefreshTokenRepository.findAllByAdminId(adminId);
            if (refreshTokens.size() >= MAX_SESSIONS_PER_ADMIN) {
                // Sort by dateLogin ascending (oldest first)
                refreshTokens.sort(Comparator.comparing(AdminRefreshToken::getDateLogin));

                // Remove oldest sessions until we are below the limit
                int toRemove = refreshTokens.size() - MAX_SESSIONS_PER_ADMIN + 1;
                for (int i = 0; i < toRemove; i++) {
                    AdminRefreshToken oldest = refreshTokens.get(i);
                    adminRefreshTokenRepository.delete(oldest);
                    log.info("Evicted oldest session for adminId: {} (Session ID: {})", adminId, oldest.getAdminRefreshTokenId());

                    // Clean up associated access tokens using sessionId
                    if (oldest.getSessionId() != null) {
                        List<AdminAccessToken> accessTokens = adminAccessTokenRepository.findAllBySessionId(oldest.getSessionId());
                        for (AdminAccessToken at : accessTokens) {
                            adminAccessTokenRepository.delete(at);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error limiting concurrent sessions for adminId: {}", adminId, e);
        }
    }
}
