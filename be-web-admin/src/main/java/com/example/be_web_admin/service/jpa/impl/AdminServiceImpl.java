package com.example.be_web_admin.service.jpa.impl;

import com.example.be_web_admin.model.redis.AdminAccessToken;
import com.example.be_web_admin.model.redis.AdminRefreshToken;
import com.example.be_web_admin.model.jpa.Admin;
import com.example.be_web_admin.model.jpa.Course;
import com.example.be_web_admin.repository.jpa.CourseRepository;
import com.example.be_web_admin.security.jwt.user.AdminJwtTokenProvider;


import com.example.be_web_admin.repository.jpa.AdminRepository;
import com.example.be_web_admin.service.redis.impl.AdminTokenServiceImpl;
import com.example.be_web_admin.service.jpa.AdminService;
import io.lettuce.core.RedisBusyException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

//Gradle cho security
// Spring Boot Starter Security (Bao gồm BCryptPasswordEncoder)
//implementation("org.springframework.boot:spring-boot-starter-security")
//
//        // Thư viện hỗ trợ xử lý JWT (jjwt) tương thích Java 21 và Spring Boot 3
//        implementation("io.jsonwebtoken:jjwt-api:0.12.5")
//        runtimeOnly("io.jsonwebtoken:jjwt-impl:0.12.5")
//        runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.12.5")
//
//        // Test dependencies cho Security (nếu cần viết Unit Test)
//        testImplementation("org.springframework.security:spring-security-test")

@Service
public class AdminServiceImpl implements AdminService {

    private final AdminRepository adminRepository;

    private final CourseRepository courseRepository;

    private final AdminTokenServiceImpl adminTokenService;

    @Autowired
    private AdminJwtTokenProvider adminJwtTokenProvider;

//    @Autowired
//    private RedisTemplate<String, String> redisTemplate;

    public AdminServiceImpl(AdminRepository adminRepository, CourseRepository courseRepository, AdminTokenServiceImpl adminTokenService) {
        this.adminRepository = adminRepository;
        this.courseRepository = courseRepository;
        this.adminTokenService = adminTokenService;
    }

    @Override
    public boolean addAdmin(Admin admin, Long courseId) throws JpaSystemException {
        Course courseFound = courseRepository.findCourseByCourseId(courseId);
        if(courseFound != null) {

            courseFound.getAdmins().add(admin);
            admin.setCourse(courseFound);

            adminRepository.save(admin);
            return true;
        }
        return false;
    }

    @Override
    public Object loginAdmin(Long adminId, String password) throws RedisBusyException, JpaSystemException {
        // 1. Tìm sinh viên theo ID
        Admin adminFound = adminRepository.findAdminByAdminId(adminId);
        if (adminFound == null || !comparePasswordBcrypt(password, adminFound.getPassword(), 12)) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("message", "Admin Id or password is wrong.");
            errorResponse.put("data", null);
            return errorResponse;
        }

        // 2. Tạo cặp JWT Token RIÊNG BIỆT (Access Token & Refresh Token)
        String accessToken = adminJwtTokenProvider.generateAccessToken(adminFound.getAdminId());
        String refreshToken = adminJwtTokenProvider.generateRefreshToken(adminFound.getAdminId());
        LocalDateTime now = LocalDateTime.now();

        // 3. Lưu Access Token vào Cache
        AdminAccessToken adminAccessToken = new AdminAccessToken();
        adminAccessToken.setJwtToken(accessToken);
        adminAccessToken.setAdminId(adminId);
        adminAccessToken.setDateLogin(now);

        if (!adminTokenService.addAdminAccessToken(adminAccessToken)) {
            throw new IllegalStateException("Failed to cache access token");
        }

        // 4. Lưu Refresh Token
        AdminRefreshToken adminRefreshToken = new AdminRefreshToken();
        adminRefreshToken.setJwtToken(refreshToken);
        adminRefreshToken.setAdminId(adminId);
        adminRefreshToken.setDateLogin(now);

        if (!adminTokenService.addAdminRefreshToken(adminRefreshToken)) {
            throw new IllegalStateException("Failed to cache refresh token");
        }

        Map<String, Object> responseSuccessData = new HashMap<>();
        responseSuccessData.put("adminId", adminFound.getAdminId());
        responseSuccessData.put("adminName", adminFound.getAdminName());
        responseSuccessData.put("accessToken", accessToken);
        responseSuccessData.put("refreshToken", refreshToken);

        Map<String, Object> responseSuccess = new HashMap<>();
        responseSuccess.put("success", true);
        responseSuccess.put("message", "Login successfully");
        responseSuccess.put("data", responseSuccessData);

        return responseSuccess;
    }

    @Override
    public Map<String, Object> getAdminInfo(Long adminId) throws JpaSystemException {
        Map<String, Object> responseData = new HashMap<>();
        Admin adminFound = adminRepository.findAdminByAdminId(adminId);
        if (adminFound != null) {
            responseData.put("adminId", adminFound.getAdminId());
            responseData.put("adminName", adminFound.getAdminName());
            responseData.put("gender", adminFound.getGender());
            responseData.put("dateOfBirthAdmin", adminFound.getDateOfBirthAdmin());
        }
        return responseData;
    }

    @Override
    public Map<String, Object> getAdminDetailInformation(Long adminId) throws JpaSystemException {
        Map<String, Object> responseData = new HashMap<>();
        Admin adminFound = adminRepository.findAdminByAdminId(adminId);
        if (adminFound != null) {
            responseData.put("adminId", adminFound.getAdminId());
            responseData.put("address", adminFound.getAddress());
            responseData.put("idCard", adminFound.getIdCard());
            responseData.put("industry", adminFound.getCourse().getIndustry());
            responseData.put("faculty", adminFound.getCourse().getFaculty());
            responseData.put("trainingSystem", adminFound.getCourse().getTrainingSystem());
            responseData.put("typeOfTraining", adminFound.getCourse().getTypeOfTraining());
            responseData.put("major", adminFound.getCourse().getMajor());
            responseData.put("branch", adminFound.getCourse().getBranch());
        }
        return responseData;
    }

    @Override
    public List<Admin> getAllAdmins() throws JpaSystemException {
        return adminRepository.findAll();
    }

    @Override
    public String getAdminNameByAdminId(Long adminId) throws JpaSystemException {
        if (adminId == null) {
            return null;
        }
        Admin adminFound = adminRepository.findAdminByAdminId(adminId);
        if (adminFound != null) {
            return adminFound.getAdminName();
        }
        return null;
    }



//    public String generateHash(String rawText, int strength) {
//        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(strength);
//        return encoder.encode(rawText);
//    }

    @Override
    public boolean comparePasswordBcrypt(String rawText, String hashedPassword, int strength) {
        if (rawText == null || hashedPassword == null) {
            return false;
        }
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(strength);
        return encoder.matches(rawText, hashedPassword);
    }
}
