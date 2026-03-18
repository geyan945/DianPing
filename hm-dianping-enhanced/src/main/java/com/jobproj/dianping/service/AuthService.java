package com.jobproj.dianping.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobproj.dianping.common.api.BizException;
import com.jobproj.dianping.common.constants.ErrorCode;
import com.jobproj.dianping.common.constants.RedisKeys;
import com.jobproj.dianping.common.util.JwtUtil;
import com.jobproj.dianping.common.util.UserContext;
import com.jobproj.dianping.dto.CurrentUserResponse;
import com.jobproj.dianping.dto.LoginRequest;
import com.jobproj.dianping.dto.LoginResponse;
import com.jobproj.dianping.entity.User;
import com.jobproj.dianping.repository.UserRepository;
import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expire-seconds}")
    private long jwtExpireSeconds;

    public void sendCode(String phone) {
        String code = String.format("%06d", ThreadLocalRandom.current().nextInt(1000000));
        stringRedisTemplate.opsForValue().set(RedisKeys.LOGIN_CODE_PREFIX + phone, code, Duration.ofMinutes(2));
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        String cachedCode = stringRedisTemplate.opsForValue().get(RedisKeys.LOGIN_CODE_PREFIX + request.getPhone());
        if (cachedCode == null || !cachedCode.equals(request.getCode())) {
            throw new BizException(ErrorCode.BIZ_ERROR, "验证码错误或已过期");
        }

        User user = userRepository.findByPhone(request.getPhone()).orElseGet(() -> {
            User newUser = new User();
            newUser.setPhone(request.getPhone());
            newUser.setNickName("dp_" + request.getPhone().substring(request.getPhone().length() - 4));
            return userRepository.save(newUser);
        });

        String token = JwtUtil.generateToken(user.getId(), jwtSecret, jwtExpireSeconds);
        cacheSession(token, user);
        stringRedisTemplate.delete(RedisKeys.LOGIN_CODE_PREFIX + request.getPhone());
        return new LoginResponse(user.getId(), user.getNickName(), token);
    }

    public CurrentUserResponse me() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.UNAUTHORIZED, "用户不存在"));
        return new CurrentUserResponse(user.getId(), user.getPhone(), user.getNickName());
    }

    public boolean isSessionActive(String token) {
        return Boolean.TRUE.equals(stringRedisTemplate.hasKey(RedisKeys.LOGIN_TOKEN_PREFIX + token));
    }

    private void cacheSession(String token, User user) {
        try {
            String session = objectMapper.writeValueAsString(new CurrentUserResponse(user.getId(), user.getPhone(), user.getNickName()));
            stringRedisTemplate.opsForValue().set(RedisKeys.LOGIN_TOKEN_PREFIX + token, session, Duration.ofSeconds(jwtExpireSeconds));
        } catch (JsonProcessingException e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "登录会话缓存失败");
        }
    }
}
