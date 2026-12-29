package com.chengyi.security;

import com.chengyi.common.BizException;
import com.chengyi.entity.User;
import com.chengyi.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtUtilTest {

    @Mock
    private UserMapper userMapper;

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil("0123456789abcdef".repeat(4), 60, 30, userMapper);
    }

    @Test
    void authenticateQueriesUserOnceAndUsesCurrentDatabaseRole() {
        User user = activeUser();
        user.setRole("MASTER");
        when(userMapper.selectById(7L)).thenReturn(user);
        String token = jwtUtil.issue(7L, "LEARNER", 2L);

        CurrentUser current = jwtUtil.authenticate(token);

        assertEquals(7L, current.id());
        assertEquals("MASTER", current.role());
        verify(userMapper, times(1)).selectById(7L);
    }

    @Test
    void authenticateRejectsDisabledUser() {
        User user = activeUser();
        user.setStatus("INACTIVE");
        when(userMapper.selectById(7L)).thenReturn(user);
        String token = jwtUtil.issue(7L, "LEARNER", 2L);

        BizException error = assertThrows(BizException.class, () -> jwtUtil.authenticate(token));

        assertEquals(401, error.getCode());
    }

    @Test
    void authenticateRejectsStaleTokenVersion() {
        User user = activeUser();
        when(userMapper.selectById(7L)).thenReturn(user);
        String staleToken = jwtUtil.issue(7L, "LEARNER", 1L);

        BizException error = assertThrows(BizException.class, () -> jwtUtil.authenticate(staleToken));

        assertEquals(401, error.getCode());
    }

    @Test
    void refreshTokenCannotAuthenticateApiRequest() {
        String refreshToken = jwtUtil.issueRefresh(7L, "LEARNER", 2L);

        BizException error = assertThrows(BizException.class, () -> jwtUtil.authenticate(refreshToken));

        assertEquals(401, error.getCode());
    }

    @Test
    void accessTokenCannotRefreshSession() {
        String accessToken = jwtUtil.issue(7L, "LEARNER", 2L);

        BizException error = assertThrows(BizException.class, () -> jwtUtil.authenticateRefresh(accessToken));

        assertEquals(401, error.getCode());
    }

    @Test
    void refreshTokenUsesCurrentDatabaseUser() {
        User user = activeUser();
        when(userMapper.selectById(7L)).thenReturn(user);
        String refreshToken = jwtUtil.issueRefresh(7L, "LEARNER", 2L);

        User authenticated = jwtUtil.authenticateRefresh(refreshToken);

        assertEquals(7L, authenticated.getId());
        verify(userMapper, times(1)).selectById(7L);
    }

    private User activeUser() {
        User user = new User();
        user.setId(7L);
        user.setRole("LEARNER");
        user.setStatus("ACTIVE");
        user.setTokenVersion(2L);
        return user;
    }
}
