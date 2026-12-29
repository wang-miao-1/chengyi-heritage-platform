package com.chengyi.service;

import com.chengyi.ai.AiProperties;
import com.chengyi.common.BizException;
import com.chengyi.dto.AiQuotaVO;
import com.chengyi.entity.OperationConfig;
import com.chengyi.mapper.OperationConfigMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiQuotaConfigServiceTest {

    @Mock private OperationConfigMapper configMapper;

    private AiQuotaConfigService quotaConfigService;

    @BeforeEach
    void setUp() {
        AiProperties properties = new AiProperties();
        properties.setDailyQuota(37);
        quotaConfigService = new AiQuotaConfigService(configMapper, properties);
    }

    @Test
    void validConfiguredQuotaOverridesEnvironmentDefault() {
        when(configMapper.selectOne(any())).thenReturn(config(" 88 "));

        AiQuotaVO quota = quotaConfigService.getQuota();

        assertEquals(88, quota.dailyQuota());
        assertEquals(37, quota.defaultDailyQuota());
    }

    @Test
    void missingQuotaFallsBackToEnvironmentDefault() {
        when(configMapper.selectOne(any())).thenReturn(null);

        assertEquals(37, quotaConfigService.getEffectiveDailyQuota());
    }

    @Test
    void invalidQuotasFallBackToEnvironmentDefault() {
        List<String> invalidValues = Arrays.asList(null, "", "not-a-number", "0", "-1", "100001");
        for (String value : invalidValues) {
            when(configMapper.selectOne(any())).thenReturn(config(value));
            assertEquals(37, quotaConfigService.getEffectiveDailyQuota());
        }
    }

    @Test
    void updateRejectsValuesOutsideAllowedRange() {
        List<Integer> invalidValues = Arrays.asList(null, 0, -1, 100001);

        for (Integer value : invalidValues) {
            assertThrows(BizException.class, () -> quotaConfigService.updateDailyQuota(value));
        }
        verifyNoInteractions(configMapper);
    }

    @Test
    void updateModifiesExistingPrivateConfig() {
        OperationConfig existing = config("20");
        existing.setId(6L);
        when(configMapper.selectOne(any())).thenReturn(existing);

        AiQuotaVO quota = quotaConfigService.updateDailyQuota(99);

        assertEquals(99, quota.dailyQuota());
        assertEquals(37, quota.defaultDailyQuota());
        assertEquals("ai.daily-quota", existing.getConfigKey());
        assertEquals("99", existing.getConfigValue());
        assertEquals(0, existing.getIsPublic());
        verify(configMapper).updateById(same(existing));
        verify(configMapper, never()).insert(any(OperationConfig.class));
    }

    @Test
    void updateInsertsMissingPrivateConfig() {
        when(configMapper.selectOne(any())).thenReturn(null);

        quotaConfigService.updateDailyQuota(100000);

        ArgumentCaptor<OperationConfig> captor = ArgumentCaptor.forClass(OperationConfig.class);
        verify(configMapper).insert(captor.capture());
        OperationConfig inserted = captor.getValue();
        assertEquals("ai.daily-quota", inserted.getConfigKey());
        assertEquals("100000", inserted.getConfigValue());
        assertEquals(0, inserted.getIsPublic());
        verify(configMapper, never()).updateById(any(OperationConfig.class));
    }

    @Test
    void concurrentInsertConflictUpdatesWinningConfig() {
        OperationConfig existing = config("20");
        existing.setId(8L);
        when(configMapper.selectOne(any())).thenReturn(null, existing);
        doThrow(new DuplicateKeyException("uk_operation_config_key"))
                .when(configMapper).insert(any(OperationConfig.class));

        AiQuotaVO quota = quotaConfigService.updateDailyQuota(66);

        assertEquals(66, quota.dailyQuota());
        assertEquals("66", existing.getConfigValue());
        assertEquals(0, existing.getIsPublic());
        verify(configMapper).updateById(same(existing));
    }

    private OperationConfig config(String value) {
        OperationConfig config = new OperationConfig();
        config.setConfigKey("ai.daily-quota");
        config.setConfigValue(value);
        return config;
    }
}
