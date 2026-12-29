package com.chengyi.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.chengyi.common.BizException;
import com.chengyi.dto.LoginResponse;
import com.chengyi.dto.RegisterRequest;
import com.chengyi.dto.SmsLoginRequest;
import com.chengyi.dto.SmsRegisterRequest;
import com.chengyi.entity.User;
import com.chengyi.mapper.UserMapper;
import com.chengyi.security.JwtUtil;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserMapper userMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtUtil jwtUtil;
    @Mock
    private SmsVerificationService smsVerificationService;
    @Mock
    private PointsService pointsService;

    private AuthService authService;

    @BeforeAll
    static void initMybatisMetadata() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), User.class);
    }

    @BeforeEach
    void setUp() {
        authService = new AuthService(userMapper, passwordEncoder, jwtUtil, smsVerificationService, pointsService);
    }

    @Test
    void smsLoginConsumesLoginCodeAndIssuesBothTokens() {
        User user = activeUser();
        when(userMapper.selectOne(any())).thenReturn(user);
        when(jwtUtil.issue(7L, "LEARNER", 2L)).thenReturn("access");
        when(jwtUtil.issueRefresh(7L, "LEARNER", 2L)).thenReturn("refresh");

        LoginResponse response = authService.loginWithSms(new SmsLoginRequest("13800000000", "123456"));

        assertEquals("access", response.token());
        assertEquals("refresh", response.refreshToken());
        assertEquals(7L, response.user().id());
        verify(smsVerificationService).verify("13800000000", "LOGIN", "123456");
        verify(passwordEncoder, never()).encode(any());
        verify(userMapper, never()).update(isNull(), any());
    }

    @Test
    void passwordRegistrationConsumesRegisterCodeAndMarksPhoneVerified() {
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode("secret123")).thenReturn("encoded-password");
        when(userMapper.insert(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(9L);
            return 1;
        });
        when(jwtUtil.issue(any(), any(), any(Long.class))).thenReturn("access");
        when(jwtUtil.issueRefresh(any(), any(), any(Long.class))).thenReturn("refresh");

        authService.register(new RegisterRequest("13700000000", "123456", "secret123", "密码学员"));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).insert(userCaptor.capture());
        assertEquals("encoded-password", userCaptor.getValue().getPassword());
        assertEquals(1, userCaptor.getValue().getPhoneVerified());
        verify(smsVerificationService).verify("13700000000", "REGISTER", "123456");
    }

    @Test
    void smsRegistrationConsumesRegisterCodeAndMarksPhoneVerified() {
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode(any())).thenReturn("encoded-random-password");
        when(userMapper.insert(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(8L);
            return 1;
        });
        when(jwtUtil.issue(any(), any(), any(Long.class))).thenReturn("access");
        when(jwtUtil.issueRefresh(any(), any(), any(Long.class))).thenReturn("refresh");

        LoginResponse response = authService.registerWithSms(
                new SmsRegisterRequest("13900000000", "654321", "新学员"));

        assertEquals("新学员", response.user().nickname());
        verify(smsVerificationService).verify("13900000000", "REGISTER", "654321");
        verify(userMapper).insert(any(User.class));
    }

    @Test
    void firstSmsLoginOfUnverifiedAccountReplacesPasswordAndInvalidatesOldTokens() {
        User user = activeUser();
        user.setPhoneVerified(0);
        user.setPassword("attacker-password-hash");
        when(userMapper.selectOne(any())).thenReturn(user);
        when(passwordEncoder.encode(any())).thenReturn("encoded-random-password");
        when(jwtUtil.issue(7L, "LEARNER", 3L)).thenReturn("access");
        when(jwtUtil.issueRefresh(7L, "LEARNER", 3L)).thenReturn("refresh");

        LoginResponse response = authService.loginWithSms(new SmsLoginRequest("13800000000", "123456"));

        assertEquals("encoded-random-password", user.getPassword());
        assertEquals(1, user.getPhoneVerified());
        assertEquals(3L, user.getTokenVersion());
        assertEquals("access", response.token());
        ArgumentCaptor<String> rawPasswordCaptor = ArgumentCaptor.forClass(String.class);
        verify(passwordEncoder).encode(rawPasswordCaptor.capture());
        assertFalse(rawPasswordCaptor.getValue().isBlank());
        assertNotEquals("attacker-password-hash", rawPasswordCaptor.getValue());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaUpdateWrapper<User>> updateCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(userMapper).update(isNull(), updateCaptor.capture());
        assertTrue(updateCaptor.getValue().getParamNameValuePairs().containsValue("encoded-random-password"));
        assertTrue(updateCaptor.getValue().getSqlSet().contains("token_version = token_version + 1"));
    }

    @Test
    void smsLoginDoesNotRegisterUnknownPhone() {
        when(userMapper.selectOne(any())).thenReturn(null);

        BizException exception = assertThrows(BizException.class,
                () -> authService.loginWithSms(new SmsLoginRequest("13600000000", "123456")));

        assertEquals(401, exception.getCode());
        verify(userMapper, never()).insert(any(User.class));
    }

    @Test
    void refreshKeepsRefreshTokenAndIssuesNewAccessToken() {
        User user = activeUser();
        when(jwtUtil.authenticateRefresh("old-refresh")).thenReturn(user);
        when(jwtUtil.issue(7L, "LEARNER", 2L)).thenReturn("new-access");

        LoginResponse response = authService.refresh("old-refresh");

        assertEquals("new-access", response.token());
        assertEquals("old-refresh", response.refreshToken());
    }

    private User activeUser() {
        User user = new User();
        user.setId(7L);
        user.setPhone("13800000000");
        user.setNickname("学员");
        user.setPhoneVerified(1);
        user.setRole("LEARNER");
        user.setStatus("ACTIVE");
        user.setTokenVersion(2L);
        return user;
    }
}
