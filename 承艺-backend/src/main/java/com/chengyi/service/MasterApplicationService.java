package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.entity.FileAsset;
import com.chengyi.entity.MasterApplication;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.MasterApplicationMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MasterApplicationService {
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";

    private final MasterApplicationMapper masterApplicationMapper;
    private final UserMapper userMapper;
    private final WorkMapper workMapper;
    private final StorageService storageService;
    private final ObjectMapper objectMapper;

    public MasterApplicationService(MasterApplicationMapper masterApplicationMapper,
                                    UserMapper userMapper,
                                    WorkMapper workMapper,
                                    StorageService storageService,
                                    ObjectMapper objectMapper) {
        this.masterApplicationMapper = masterApplicationMapper;
        this.userMapper = userMapper;
        this.workMapper = workMapper;
        this.storageService = storageService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public MasterApplication apply(Long userId, String realName, String craftType, String bio,
                                   List<Long> workIds, List<Long> imageFileIds) {
        Long pendingCount = masterApplicationMapper.selectCount(Wrappers.<MasterApplication>lambdaQuery()
                .eq(MasterApplication::getUserId, userId)
                .eq(MasterApplication::getStatus, STATUS_PENDING));
        if (pendingCount != null && pendingCount > 0) {
            throw new BizException(409, "已有待审核的传承人申请，请等待处理");
        }
        List<Long> safeWorkIds = workIds == null ? List.of() : workIds;
        List<Long> safeFileIds = imageFileIds == null ? List.of() : imageFileIds;
        if (safeWorkIds.size() + safeFileIds.size() > 9) {
            throw new BizException(400, "代表作品合计最多 9 个");
        }

        MasterApplication app = new MasterApplication();
        app.setUserId(userId);
        app.setRealName(realName.trim());
        app.setCraftType(craftType.trim());
        app.setBio(bio);
        app.setWorkUrls(resolveWorkUrls(userId, safeWorkIds, safeFileIds));
        app.setStatus(STATUS_PENDING);
        masterApplicationMapper.insert(app);
        return app;
    }

    private String resolveWorkUrls(Long userId, List<Long> workIds, List<Long> fileIds) {
        LinkedHashSet<String> urls = new LinkedHashSet<>();
        if (!workIds.isEmpty()) {
            Map<Long, Work> works = workMapper.selectBatchIds(workIds).stream()
                    .collect(Collectors.toMap(Work::getId, Function.identity()));
            for (Long workId : workIds) {
                Work work = works.get(workId);
                if (work == null || !userId.equals(work.getUserId())) {
                    throw new BizException(403, "只能选择自己的作品作为代表作");
                }
                urls.add(work.getImageUrl());
            }
        }
        for (Long fileId : fileIds) {
            FileAsset asset = storageService.get(fileId);
            if (!userId.equals(asset.getOwnerId())) {
                throw new BizException(403, "只能使用自己上传的代表作图片");
            }
            urls.add(asset.getUrl());
        }
        if (urls.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(new ArrayList<>(urls));
        } catch (JsonProcessingException ex) {
            throw new BizException(400, "代表作品处理失败，请重试");
        }
    }

    public List<MasterApplication> myApplications(Long userId) {
        return masterApplicationMapper.selectList(Wrappers.<MasterApplication>lambdaQuery()
                .eq(MasterApplication::getUserId, userId)
                .orderByDesc(MasterApplication::getId));
    }

    public List<MasterApplication> pending() {
        return masterApplicationMapper.selectList(Wrappers.<MasterApplication>lambdaQuery()
                .eq(MasterApplication::getStatus, STATUS_PENDING)
                .orderByAsc(MasterApplication::getId));
    }

    @Transactional
    public MasterApplication review(Long id, Long adminId, boolean approved, String remark) {
        MasterApplication app = masterApplicationMapper.selectById(id);
        if (app == null) {
            throw new BizException(404, "申请不存在");
        }
        if (!STATUS_PENDING.equals(app.getStatus())) {
            throw new BizException(409, "该申请已审核，不可重复处理");
        }
        app.setStatus(approved ? STATUS_APPROVED : STATUS_REJECTED);
        app.setReviewRemark(remark);
        app.setReviewedBy(adminId);
        app.setReviewedAt(LocalDateTime.now());
        masterApplicationMapper.updateById(app);
        if (approved) {
            User user = userMapper.selectById(app.getUserId());
            if (user != null) {
                user.setRole("MASTER");
                userMapper.updateById(user);
            }
        }
        return app;
    }
}
