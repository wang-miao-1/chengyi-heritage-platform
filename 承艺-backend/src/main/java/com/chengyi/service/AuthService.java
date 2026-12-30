package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.LoginRequest;
import com.chengyi.dto.LoginResponse;
import com.chengyi.dto.RegisterRequest;
import com.chengyi.dto.SmsLoginRequest;
import com.chengyi.dto.SmsRegisterRequest;
import com.chengyi.dto.UpdateProfileRequest;
import com.chengyi.dto.UserVO;
import com.chengyi.entity.User;
import com.chengyi.mapper.UserMapper;
import com.chengyi.security.JwtUtil;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/** 认证业务：密码、短信验证码、刷新令牌与账号安全事件。 */
@Service
public class AuthService {

    private static final String DEFAULT_ROLE = "LEARNER";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final SmsVerificationService smsVerificationService;
    private final PointsService pointsService;

    public AuthService(UserMapper userMapper, PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil, SmsVerificationService smsVerificationService,
                       PointsService pointsService) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.smsVerificationService = smsVerificationService;
        this.pointsService = pointsService;
    }

    @Transactional
    public LoginResponse register(RegisterRequest request) {
        ensurePhoneAvailable(request.phone());
        smsVerificationService.verify(request.phone(), "REGISTER", request.code());
        User user = newUser(request.phone(), request.nickname());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setPhoneVerified(1);
        userMapper.insert(user);
        pointsService.grantBadge(user.getId(), "NEWCOMER");
        return buildLoginResponse(user);
    }

    public LoginResponse login(LoginRequest request) {
        User user = findByPhone(request.phone());
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new BizException(401, "手机号或密码不正确");
        }
        ensureActive(user);
        return buildLoginResponse(user);
    }

    /** 短信登录不自动注册，避免把注册用途误用于已有账号。 */
    public LoginResponse loginWithSms(SmsLoginRequest request) {
        smsVerificationService.verify(request.phone(), "LOGIN", request.code());
        User user = findByPhone(request.phone());
        if (user == null) {
            throw new BizException(401, "手机号或验证码不正确");
        }
        ensureActive(user);
        markPhoneVerified(user);
        return buildLoginResponse(user);
    }

    @Transactional
    public LoginResponse registerWithSms(SmsRegisterRequest request) {
        ensurePhoneAvailable(request.phone());
        smsVerificationService.verify(request.phone(), "REGISTER", request.code());
        User user = newUser(request.phone(), request.nickname());
        // 短信注册用户未设置登录密码；随机密文不可用于密码登录，也不返回给客户端。
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setPhoneVerified(1);
        userMapper.insert(user);
        pointsService.grantBadge(user.getId(), "NEWCOMER");
        return buildLoginResponse(user);
    }

    /** 刷新访问令牌；长期刷新令牌保持原值，改密/注销等安全事件会令其整体失效。 */
    public LoginResponse refresh(String refreshToken) {
        User user = jwtUtil.authenticateRefresh(refreshToken);
        long tokenVersion = user.getTokenVersion() == null ? 0L : user.getTokenVersion();
        String token = jwtUtil.issue(user.getId(), user.getRole(), tokenVersion);
        return new LoginResponse(token, refreshToken, toVO(user));
    }

    public UserVO currentUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(401, "登录状态已失效，请重新登录");
        }
        return toVO(user);
    }

    @Transactional
    public UserVO updateProfile(Long userId, UpdateProfileRequest request) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(401, "登录状态已失效，请重新登录");
        }
        if (request.nickname() != null) {
            String nickname = request.nickname().trim();
            if (nickname.isEmpty()) {
                throw new BizException(400, "昵称不能为空");
            }
            user.setNickname(nickname);
        }
        if (request.avatarUrl() != null) {
            String avatar = request.avatarUrl().trim();
            if (!avatar.isEmpty() && (avatar.startsWith("//")
                    || !(avatar.startsWith("https://") || avatar.startsWith("http://") || avatar.startsWith("/")))) {
                throw new BizException(400, "头像地址仅支持 HTTP(S) 或站内路径");
            }
            user.setAvatarUrl(avatar);
        }
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        return toVO(user);
    }

    @Transactional
    public void changePassword(Long userId, String oldPwd, String newPwd) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(401, "登录状态已失效，请重新登录");
        }
        if (!passwordEncoder.matches(oldPwd, user.getPassword())) {
            throw new BizException(400, "原密码不正确");
        }
        if (newPwd == null || newPwd.isBlank()) {
            throw new BizException(400, "新密码不能为空");
        }
        user.setPassword(passwordEncoder.encode(newPwd));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        invalidateTokens(userId);
    }

    @Transactional
    public void deactivate(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(401, "登录状态已失效，请重新登录");
        }
        user.setStatus(STATUS_INACTIVE);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        invalidateTokens(userId);
    }

    private User newUser(String phone, String nickname) {
        User user = new User();
        user.setPhone(phone);
        user.setNickname(resolveNickname(nickname, phone));
        user.setRole(DEFAULT_ROLE);
        user.setStatus(STATUS_ACTIVE);
        user.setTokenVersion(0L);
        return user;
    }

    private User findByPhone(String phone) {
        return userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getPhone, phone));
    }

    private void ensurePhoneAvailable(String phone) {
        Long exists = userMapper.selectCount(Wrappers.<User>lambdaQuery().eq(User::getPhone, phone));
        if (exists != null && exists > 0) {
            throw new BizException(409, "该手机号已被注册");
        }
    }

    private void ensureActive(User user) {
        if (!STATUS_ACTIVE.equals(user.getStatus())) {
            throw new BizException(403, "账号已被停用，请联系管理员");
        }
    }

    private void markPhoneVerified(User user) {
        if (Integer.valueOf(1).equals(user.getPhoneVerified())) {
            return;
        }
        // 未验证账号可能由旧密码注册流程预建；首次短信验证时废弃原密码及全部旧令牌。
        String randomPassword = passwordEncoder.encode(UUID.randomUUID().toString());
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, user.getId())
                .set(User::getPassword, randomPassword)
                .setSql("phone_verified = 1, token_version = token_version + 1"));
        user.setPassword(randomPassword);
        user.setPhoneVerified(1);
        long tokenVersion = user.getTokenVersion() == null ? 0L : user.getTokenVersion();
        user.setTokenVersion(tokenVersion + 1);
    }

    private LoginResponse buildLoginResponse(User user) {
        long tokenVersion = user.getTokenVersion() == null ? 0L : user.getTokenVersion();
        String token = jwtUtil.issue(user.getId(), user.getRole(), tokenVersion);
        String refreshToken = jwtUtil.issueRefresh(user.getId(), user.getRole(), tokenVersion);
        return new LoginResponse(token, refreshToken, toVO(user));
    }

    private UserVO toVO(User user) {
        return new UserVO(user.getId(), user.getPhone(), user.getNickname(),
                user.getRole(), user.getAvatarUrl(), user.getBio(),
                user.getPoints(), user.getLevel());
    }

    private String resolveNickname(String nickname, String phone) {
        if (nickname != null && !nickname.isBlank()) {
            return nickname.trim();
        }
        return "承艺用户" + phone.substring(phone.length() - 4);
    }

    private void invalidateTokens(Long userId) {
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, userId)
                .setSql("token_version = token_version + 1"));
    }
}
