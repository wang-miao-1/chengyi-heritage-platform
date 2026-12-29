package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.common.BizException;
import com.chengyi.dto.ContentAppealVO;
import com.chengyi.dto.CreateContentAppealRequest;
import com.chengyi.dto.HandleContentAppealRequest;
import com.chengyi.dto.PageResult;
import com.chengyi.entity.Archive;
import com.chengyi.entity.ContentAppeal;
import com.chengyi.entity.Course;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.ContentAppealMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ContentAppealService {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_ACCEPTED = "ACCEPTED";
    public static final String STATUS_REJECTED = "REJECTED";

    private static final String TARGET_PENDING = "PENDING";
    private static final String TARGET_REJECTED = "REJECTED";
    private static final Set<String> TARGET_TYPES = Set.of("ARCHIVE", "WORK", "COURSE");
    private static final Set<String> STATUSES = Set.of(STATUS_PENDING, STATUS_ACCEPTED, STATUS_REJECTED);

    private final ContentAppealMapper appealMapper;
    private final ArchiveMapper archiveMapper;
    private final WorkMapper workMapper;
    private final CourseMapper courseMapper;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    public ContentAppealService(ContentAppealMapper appealMapper, ArchiveMapper archiveMapper,
                                WorkMapper workMapper, CourseMapper courseMapper, UserMapper userMapper,
                                ObjectMapper objectMapper, ApplicationEventPublisher eventPublisher) {
        this.appealMapper = appealMapper;
        this.archiveMapper = archiveMapper;
        this.workMapper = workMapper;
        this.courseMapper = courseMapper;
        this.userMapper = userMapper;
        this.objectMapper = objectMapper;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public ContentAppealVO create(Long appellantId, CreateContentAppealRequest request) {
        String targetType = normalizeTargetType(request.targetType());
        if (request.targetId() == null || request.targetId() <= 0) {
            throw new BizException(400, "申诉对象 id 必须为正数");
        }
        String reason = requiredText(request.reason(), "申诉理由", 2000);
        List<String> evidenceUrls = normalizeEvidenceUrls(request.evidenceUrls());
        TargetSnapshot target = requireTarget(targetType, request.targetId());
        if (!appellantId.equals(target.ownerId())) {
            throw new BizException(403, "只能申诉自己发布的内容");
        }
        if (!TARGET_REJECTED.equals(target.status())) {
            throw new BizException(409, "仅审核已驳回的内容可提交申诉");
        }

        Long pendingCount = appealMapper.selectCount(Wrappers.<ContentAppeal>lambdaQuery()
                .eq(ContentAppeal::getAppellantId, appellantId)
                .eq(ContentAppeal::getTargetType, targetType)
                .eq(ContentAppeal::getTargetId, request.targetId())
                .eq(ContentAppeal::getStatus, STATUS_PENDING));
        if (pendingCount != null && pendingCount > 0) {
            throw duplicatePending();
        }

        ContentAppeal appeal = new ContentAppeal();
        appeal.setAppellantId(appellantId);
        appeal.setTargetType(targetType);
        appeal.setTargetId(request.targetId());
        appeal.setReason(reason);
        appeal.setEvidenceUrls(writeEvidenceUrls(evidenceUrls));
        appeal.setStatus(STATUS_PENDING);
        appeal.setPendingAppellantId(appellantId);
        appeal.setCreatedAt(LocalDateTime.now());
        try {
            appealMapper.insert(appeal);
        } catch (DuplicateKeyException ex) {
            throw duplicatePending();
        }
        return toVOList(List.of(appeal)).get(0);
    }

    public PageResult<ContentAppealVO> mine(Long appellantId, int page, int size) {
        Page<ContentAppeal> pager = new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100));
        Page<ContentAppeal> result = appealMapper.selectPage(pager,
                Wrappers.<ContentAppeal>lambdaQuery()
                        .eq(ContentAppeal::getAppellantId, appellantId)
                        .orderByDesc(ContentAppeal::getId));
        return pageResult(result);
    }

    public PageResult<ContentAppealVO> adminPage(String status, String targetType, Long targetId,
                                                 int page, int size) {
        String normalizedStatus = optionalStatus(status);
        String normalizedTargetType = targetType == null || targetType.isBlank()
                ? null : normalizeTargetType(targetType);
        Page<ContentAppeal> pager = new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100));
        Page<ContentAppeal> result = appealMapper.selectPage(pager,
                Wrappers.<ContentAppeal>lambdaQuery()
                        .eq(normalizedStatus != null, ContentAppeal::getStatus, normalizedStatus)
                        .eq(normalizedTargetType != null, ContentAppeal::getTargetType, normalizedTargetType)
                        .eq(targetId != null, ContentAppeal::getTargetId, targetId)
                        .orderByDesc(ContentAppeal::getId));
        return pageResult(result);
    }

    @Transactional
    public ContentAppealVO handle(Long appealId, Long adminId, HandleContentAppealRequest request) {
        String resultStatus = request.status() == null ? "" : request.status().trim().toUpperCase(Locale.ROOT);
        if (!STATUS_ACCEPTED.equals(resultStatus) && !STATUS_REJECTED.equals(resultStatus)) {
            throw new BizException(400, "处理结果仅支持 ACCEPTED 或 REJECTED");
        }
        String remark = requiredText(request.remark(), "处理意见", 1000);

        ContentAppeal appeal = appealMapper.selectById(appealId);
        if (appeal == null) {
            throw new BizException(404, "申诉不存在");
        }
        if (!STATUS_PENDING.equals(appeal.getStatus())) {
            throw new BizException(409, "该申诉已处理，不可重复处理");
        }

        LocalDateTime handledAt = LocalDateTime.now();
        int updated = appealMapper.update(null, Wrappers.<ContentAppeal>lambdaUpdate()
                .eq(ContentAppeal::getId, appealId)
                .eq(ContentAppeal::getStatus, STATUS_PENDING)
                .set(ContentAppeal::getStatus, resultStatus)
                .set(ContentAppeal::getHandleRemark, remark)
                .set(ContentAppeal::getHandledBy, adminId)
                .set(ContentAppeal::getHandledAt, handledAt)
                .set(ContentAppeal::getPendingAppellantId, null));
        if (updated == 0) {
            throw new BizException(409, "该申诉已处理，不可重复处理");
        }

        if (STATUS_ACCEPTED.equals(resultStatus)) {
            restoreTarget(appeal.getTargetType(), appeal.getTargetId());
        }

        appeal.setStatus(resultStatus);
        appeal.setHandleRemark(remark);
        appeal.setHandledBy(adminId);
        appeal.setHandledAt(handledAt);
        appeal.setPendingAppellantId(null);
        if (!adminId.equals(appeal.getAppellantId())) {
            String resultText = STATUS_ACCEPTED.equals(resultStatus)
                    ? "已通过，内容已重新进入审核" : "未通过，内容保持驳回状态";
            eventPublisher.publishEvent(new UserNotificationEvent(
                    appeal.getAppellantId(), NotificationService.TYPE_APPEAL, "申诉复审结果",
                    "你提交的内容申诉" + resultText + "。处理意见：" + remark,
                    "APPEAL", appealId));
        }
        return toVOList(List.of(appeal)).get(0);
    }

    private void restoreTarget(String targetType, Long targetId) {
        int updated = switch (targetType) {
            case "WORK" -> workMapper.update(null, Wrappers.<Work>lambdaUpdate()
                    .eq(Work::getId, targetId)
                    .eq(Work::getStatus, TARGET_REJECTED)
                    .set(Work::getStatus, TARGET_PENDING)
                    .set(Work::getAuditRemark, null)
                    .set(Work::getReviewedBy, null)
                    .set(Work::getReviewedAt, null));
            case "ARCHIVE" -> archiveMapper.update(null, Wrappers.<Archive>lambdaUpdate()
                    .eq(Archive::getId, targetId)
                    .eq(Archive::getStatus, TARGET_REJECTED)
                    .set(Archive::getStatus, TARGET_PENDING)
                    .set(Archive::getReviewRemark, null)
                    .set(Archive::getReviewedBy, null)
                    .set(Archive::getReviewedAt, null));
            case "COURSE" -> courseMapper.update(null, Wrappers.<Course>lambdaUpdate()
                    .eq(Course::getId, targetId)
                    .eq(Course::getStatus, TARGET_REJECTED)
                    .set(Course::getStatus, TARGET_PENDING));
            default -> throw new BizException(409, "申诉对象类型已变化，无法复审");
        };
        if (updated == 0) {
            throw new BizException(409, "内容状态已变化，无法恢复复审，请刷新后重试");
        }
    }

    private TargetSnapshot requireTarget(String targetType, Long targetId) {
        return switch (targetType) {
            case "ARCHIVE" -> {
                Archive archive = archiveMapper.selectById(targetId);
                if (archive == null) throw new BizException(404, "申诉目标不存在");
                yield new TargetSnapshot(archive.getCreatedBy(), archive.getName(), archive.getStatus());
            }
            case "WORK" -> {
                Work work = workMapper.selectById(targetId);
                if (work == null) throw new BizException(404, "申诉目标不存在");
                yield new TargetSnapshot(work.getUserId(), work.getTitle(), work.getStatus());
            }
            case "COURSE" -> {
                Course course = courseMapper.selectById(targetId);
                if (course == null) throw new BizException(404, "申诉目标不存在");
                yield new TargetSnapshot(course.getTeacherId(), course.getTitle(), course.getStatus());
            }
            default -> throw new BizException(400, "不支持的申诉对象类型");
        };
    }

    private List<String> normalizeEvidenceUrls(List<String> evidenceUrls) {
        if (evidenceUrls == null || evidenceUrls.isEmpty()) {
            return List.of();
        }
        if (evidenceUrls.size() > 10) {
            throw new BizException(400, "申诉证据最多 10 条");
        }
        List<String> normalized = new ArrayList<>(evidenceUrls.size());
        for (String evidenceUrl : evidenceUrls) {
            String value = requiredText(evidenceUrl, "证据链接", 1000);
            try {
                URI uri = new URI(value);
                if (value.startsWith("/")) {
                    if (value.startsWith("//") || uri.isAbsolute() || uri.getRawAuthority() != null
                            || uri.getRawUserInfo() != null) {
                        throw invalidEvidenceUrl();
                    }
                } else {
                    String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
                    if (!uri.isAbsolute() || (!"http".equals(scheme) && !"https".equals(scheme))
                            || uri.getHost() == null || uri.getRawUserInfo() != null) {
                        throw invalidEvidenceUrl();
                    }
                }
            } catch (URISyntaxException ex) {
                throw invalidEvidenceUrl();
            }
            normalized.add(value);
        }
        return List.copyOf(normalized);
    }

    private String writeEvidenceUrls(List<String> evidenceUrls) {
        try {
            return objectMapper.writeValueAsString(evidenceUrls);
        } catch (JsonProcessingException ex) {
            throw new BizException(400, "申诉证据格式不正确");
        }
    }

    private List<String> readEvidenceUrls(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() { });
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String normalizeTargetType(String targetType) {
        if (targetType == null || targetType.isBlank()) {
            throw new BizException(400, "申诉对象类型不能为空");
        }
        String normalized = targetType.trim().toUpperCase(Locale.ROOT);
        if (!TARGET_TYPES.contains(normalized)) {
            throw new BizException(400, "仅支持申诉 ARCHIVE、WORK 或 COURSE");
        }
        return normalized;
    }

    private String optionalStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!STATUSES.contains(normalized)) {
            throw new BizException(400, "不支持的申诉状态");
        }
        return normalized;
    }

    private String requiredText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new BizException(400, field + "不能为空");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BizException(400, field + "最多 " + maxLength + " 个字符");
        }
        return trimmed;
    }

    private BizException invalidEvidenceUrl() {
        return new BizException(400, "证据链接仅支持合法的 HTTP(S) 地址或站内绝对路径，且不能包含用户信息");
    }

    private BizException duplicatePending() {
        return new BizException(409, "你已提交过该内容的待处理申诉，请等待管理员处理");
    }

    private PageResult<ContentAppealVO> pageResult(Page<ContentAppeal> result) {
        return new PageResult<>(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    private List<ContentAppealVO> toVOList(List<ContentAppeal> appeals) {
        if (appeals.isEmpty()) {
            return List.of();
        }
        Map<TargetKey, TargetSnapshot> targets = loadTargets(appeals);
        Set<Long> userIds = new LinkedHashSet<>();
        appeals.forEach(appeal -> {
            if (appeal.getAppellantId() != null) userIds.add(appeal.getAppellantId());
            if (appeal.getHandledBy() != null) userIds.add(appeal.getHandledBy());
        });
        Map<Long, User> users = userIds.isEmpty() ? Map.of() : userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, user -> user));
        return appeals.stream().map(appeal -> {
            TargetSnapshot target = targets.get(new TargetKey(appeal.getTargetType(), appeal.getTargetId()));
            User appellant = users.get(appeal.getAppellantId());
            User handler = users.get(appeal.getHandledBy());
            return new ContentAppealVO(appeal.getId(), appeal.getTargetType(), appeal.getTargetId(),
                    target == null ? null : target.title(), target == null ? null : target.status(),
                    appeal.getAppellantId(), appellant == null ? null : appellant.getNickname(),
                    appellant == null ? null : appellant.getAvatarUrl(), appeal.getReason(),
                    readEvidenceUrls(appeal.getEvidenceUrls()), appeal.getStatus(), appeal.getHandleRemark(),
                    appeal.getHandledBy(), handler == null ? null : handler.getNickname(),
                    appeal.getHandledAt(), appeal.getCreatedAt());
        }).toList();
    }

    private Map<TargetKey, TargetSnapshot> loadTargets(List<ContentAppeal> appeals) {
        Map<TargetKey, TargetSnapshot> targets = new HashMap<>();
        List<Long> workIds = targetIds(appeals, "WORK");
        if (!workIds.isEmpty()) {
            workMapper.selectBatchIds(workIds).forEach(work -> targets.put(new TargetKey("WORK", work.getId()),
                    new TargetSnapshot(work.getUserId(), work.getTitle(), work.getStatus())));
        }
        List<Long> archiveIds = targetIds(appeals, "ARCHIVE");
        if (!archiveIds.isEmpty()) {
            archiveMapper.selectBatchIds(archiveIds).forEach(archive -> targets.put(
                    new TargetKey("ARCHIVE", archive.getId()),
                    new TargetSnapshot(archive.getCreatedBy(), archive.getName(), archive.getStatus())));
        }
        List<Long> courseIds = targetIds(appeals, "COURSE");
        if (!courseIds.isEmpty()) {
            courseMapper.selectBatchIds(courseIds).forEach(course -> targets.put(new TargetKey("COURSE", course.getId()),
                    new TargetSnapshot(course.getTeacherId(), course.getTitle(), course.getStatus())));
        }
        return targets;
    }

    private List<Long> targetIds(List<ContentAppeal> appeals, String targetType) {
        return appeals.stream().filter(appeal -> targetType.equals(appeal.getTargetType()))
                .map(ContentAppeal::getTargetId).distinct().toList();
    }

    private record TargetKey(String targetType, Long targetId) {
    }

    private record TargetSnapshot(Long ownerId, String title, String status) {
    }
}
