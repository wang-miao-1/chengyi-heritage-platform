package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.ai.AiProperties;
import com.chengyi.common.BizException;
import com.chengyi.dto.AiQuotaVO;
import com.chengyi.entity.OperationConfig;
import com.chengyi.mapper.OperationConfigMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
public class AiQuotaConfigService {

    public static final String DAILY_QUOTA_KEY = "ai.daily-quota";
    public static final int MIN_DAILY_QUOTA = 1;
    public static final int MAX_DAILY_QUOTA = 100000;
    private static final String DESCRIPTION = "AI 每日成功任务配额";

    private final OperationConfigMapper configMapper;
    private final AiProperties properties;

    public AiQuotaConfigService(OperationConfigMapper configMapper, AiProperties properties) {
        this.configMapper = configMapper;
        this.properties = properties;
    }

    public int getEffectiveDailyQuota() {
        OperationConfig config = findConfig();
        if (config == null || config.getConfigValue() == null) {
            return properties.getDailyQuota();
        }
        try {
            int value = Integer.parseInt(config.getConfigValue().trim());
            return isValid(value) ? value : properties.getDailyQuota();
        } catch (NumberFormatException ex) {
            return properties.getDailyQuota();
        }
    }

    public AiQuotaVO getQuota() {
        return new AiQuotaVO(getEffectiveDailyQuota(), properties.getDailyQuota());
    }

    public AiQuotaVO updateDailyQuota(Integer dailyQuota) {
        if (dailyQuota == null || !isValid(dailyQuota)) {
            throw new BizException("每日配额必须为 1~100000 的整数");
        }
        OperationConfig config = findConfig();
        if (config != null) {
            update(config, dailyQuota);
        } else {
            config = new OperationConfig();
            apply(config, dailyQuota);
            try {
                configMapper.insert(config);
            } catch (DuplicateKeyException ex) {
                config = findConfig();
                if (config == null) {
                    throw ex;
                }
                update(config, dailyQuota);
            }
        }
        return new AiQuotaVO(dailyQuota, properties.getDailyQuota());
    }

    private OperationConfig findConfig() {
        return configMapper.selectOne(Wrappers.<OperationConfig>lambdaQuery()
                .eq(OperationConfig::getConfigKey, DAILY_QUOTA_KEY)
                .last("LIMIT 1"));
    }

    private void update(OperationConfig config, int dailyQuota) {
        apply(config, dailyQuota);
        configMapper.updateById(config);
    }

    private void apply(OperationConfig config, int dailyQuota) {
        config.setConfigKey(DAILY_QUOTA_KEY);
        config.setConfigValue(Integer.toString(dailyQuota));
        config.setDescription(DESCRIPTION);
        config.setIsPublic(0);
    }

    private boolean isValid(int value) {
        return value >= MIN_DAILY_QUOTA && value <= MAX_DAILY_QUOTA;
    }
}
