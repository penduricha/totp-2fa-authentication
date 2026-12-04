package com.example.be_web_admin.service.jpa.impl;

import com.example.be_web_admin.model.jpa.Admin;
import com.example.be_web_admin.model.jpa.BackupCode;
import com.example.be_web_admin.repository.jpa.AdminRepository;
import com.example.be_web_admin.repository.jpa.BackupCodeRepository;
import com.example.be_web_admin.security.password.MgmtPassword;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class BackupCodeService {

    private final BackupCodeRepository backupCodeRepository;
    private final AdminRepository adminRepository;
    private final MgmtPassword mgmtPassword;
    private final SecureRandom secureRandom = new SecureRandom();

    private static final String CODE_CHARS = "0123456789abcdefghijklmnopqrstuvwxyz";
    private static final int CODE_LENGTH = 8;
    private static final int NUM_CODES = 10;

    @Transactional
    public List<String> generateNewCodes(Long adminId) {
        Admin admin = adminRepository.findAdminByAdminId(adminId);
        if (admin == null) return List.of();

        // Xóa mã cũ
        backupCodeRepository.purgeByAdminId(adminId);

        List<String> plainCodes = new ArrayList<>();
        List<BackupCode> hashedCodes = new ArrayList<>();

        for (int i = 0; i < NUM_CODES; i++) {
            String code = generateRandomCode();
            plainCodes.add(code);

            BackupCode backupCode = new BackupCode();
            backupCode.setAdmin(admin);
            backupCode.setCodeHash(mgmtPassword.generateHash(code));
            backupCode.setUsed(false);
            hashedCodes.add(backupCode);
        }

        backupCodeRepository.saveAll(hashedCodes);
        return plainCodes;
    }

    private String generateRandomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(CODE_CHARS.charAt(secureRandom.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }

    @Transactional
    public boolean verifyAndUseCode(Long adminId, String rawCode) {
        List<BackupCode> codes = backupCodeRepository.findByAdmin_AdminIdAndUsedFalse(adminId);
        for (BackupCode code : codes) {
            if (mgmtPassword.matches(rawCode, code.getCodeHash())) {
                code.setUsed(true);
                code.setUsedAt(Instant.now());
                backupCodeRepository.save(code);
                return true;
            }
        }
        return false;
    }
}
