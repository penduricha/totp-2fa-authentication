package com.example.be_web_admin.repository.redis;

import com.example.be_web_admin.model.redis.AdminAccessToken;


import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
//'org.springframework.boot:spring-boot-starter-data-redis'
public interface AdminAccessTokenRepository extends CrudRepository<AdminAccessToken, Long> {

    AdminAccessToken findAdminAccessTokenByJwtToken(String jwtToken);

    List<AdminAccessToken> findAllByAdminId(Long adminId);

    List<AdminAccessToken> findAllBySessionId(Long sessionId);

    //Long deleteByJwtToken(String jwtToken);

}
