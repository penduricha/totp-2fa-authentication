package com.example.be_web_admin.repository.redis;


import com.example.be_web_admin.model.redis.AdminRefreshToken;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface AdminRefreshTokenRepository extends CrudRepository<AdminRefreshToken, Long> {
    AdminRefreshToken findAdminRefreshTokenByJwtToken(String jwtToken);
    List<AdminRefreshToken> findAllByAdminId(Long adminId);
}
