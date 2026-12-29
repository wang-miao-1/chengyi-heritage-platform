package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chengyi.common.BizException;
import com.chengyi.dto.ContentReportVO;
import com.chengyi.dto.CreateContentReportRequest;
import com.chengyi.dto.HandleContentReportRequest;
import com.chengyi.dto.PageResult;
import com.chengyi.entity.ContentReport;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.ContentReportMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.PostMapper;
import com.chengyi.mapper.WorkMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class ContentReportService {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_RESOLVED = "RESOLVED";
    public static final String STATUS_REJECTED = "REJECTED";

    private static final Set<String> TARGET_TYPES = Set.of("ARCHIVE", "WORK", "COURSE", "POST");
    private static final Set<String> STATUSES = Set.of(STATUS_PENDING, STATUS_RESOLVED, STATUS_REJECTED);

    private final ContentReportMapper reportMapper;
    private final ArchiveMapper archiveMapper;
    private final WorkMapper workMapper;
    private final CourseMapper courseMapper;
    private final PostMapper postMapper;
    private final ApplicationEventPublisher eventPublisher;

    public ContentReportService(ContentReportMapper reportMapper, ArchiveMapper archiveMapper,
                                WorkMapper workMapper, CourseMapper courseMapper, PostMapper postMapper,
                                ApplicationEventPublisher eventPublisher) {
        this.reportMapper = reportMapper;
        this.archiveMapper = archiveMapper;
        this.workMapper = workMapper;
        this.courseMapper = courseMapper;
        this.postMapper = postMapper;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public ContentReportVO create(Long reporterId, CreateContentReportRequest request) {
        String targetType = normalizeTargetType(request.targetType());
        requireTarget(targetType, request.targetId());

        Long pendingCount = reportMapper.selectCount(Wrappers.<ContentReport>lambdaQuery()
                .eq(ContentReport::getReporterId, reporterId)
                .eq(ContentReport::getTargetType, targetType)
                .eq(ContentReport::getTargetId, request.targetId())
                .eq(ContentReport::getStatus, STATUS_PENDING));
        if (pendingCount != null && pendingCount > 0) {
            throw duplicatePending();
        }

        ContentReport report = new ContentReport();
        report.setReporterId(reporterId);
        report.setTargetType(targetType);
        report.setTargetId(request.targetId());
        report.setReason(request.reason().trim());
        report.setDescription(trimToNull(request.description()));
        report.setStatus(STATUS_PENDING);
        report.setPendingReporterId(reporterId);
        report.setCreatedAt(LocalDateTime.now());
        try {
            reportMapper.insert(report);
        } catch (DuplicateKeyException ex) {
            throw duplicatePending();
        }
        return toVO(report);
    }

    public PageResult<ContentReportVO> mine(Long reporterId, int page, int size) {
        Page<ContentReport> pager = new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100));
        Page<ContentReport> result = reportMapper.selectPage(pager,
                Wrappers.<ContentReport>lambdaQuery()
                        .eq(ContentReport::getReporterId, reporterId)
                        .orderByDesc(ContentReport::getId));
        return pageResult(result);
    }

    public PageResult<ContentReportVO> adminPage(String status, String targetType, Long targetId,
                                                 int page, int size) {
        String normalizedStatus = optionalStatus(status);
        String normalizedTargetType = targetType == null || targetType.isBlank()
                ? null : normalizeTargetType(targetType);
        Page<ContentReport> pager = new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 100));
        Page<ContentReport> result = reportMapper.selectPage(pager,
                Wrappers.<ContentReport>lambdaQuery()
                        .eq(normalizedStatus != null, ContentReport::getStatus, normalizedStatus)
                        .eq(normalizedTargetType != null, ContentReport::getTargetType, normalizedTargetType)
                        .eq(targetId != null, ContentReport::getTargetId, targetId)
                        .orderByDesc(ContentReport::getId));
        return pageResult(result);
    }

    @Transactional
    public ContentReportVO handle(Long reportId, Long adminId, HandleContentReportRequest request) {
        String resultStatus = request.status().trim().toUpperCase(Locale.ROOT);
        if (!STATUS_RESOLVED.equals(resultStatus) && !STATUS_REJECTED.equals(resultStatus)) {
            throw new BizException(400, "处理结果仅支持 RESOLVED 或 REJECTED");
        }
        String remark = request.remark() == null ? "" : request.remark().trim();
        if (remark.isEmpty()) {
            throw new BizException(400, "处理意见不能为空");
        }
        if (remark.length() > 1000) {
            throw new BizException(400, "处理意见最多 1000 个字符");
        }

        ContentReport report = reportMapper.selectById(reportId);
        if (report == null) {
            throw new BizException(404, "举报不存在");
        }
        if (!STATUS_PENDING.equals(report.getStatus())) {
            throw new BizException(409, "该举报已处理，不可重复处理");
        }

        LocalDateTime handledAt = LocalDateTime.now();
        int updated = reportMapper.update(null, Wrappers.<ContentReport>lambdaUpdate()
                .eq(ContentReport::getId, reportId)
                .eq(ContentReport::getStatus, STATUS_PENDING)
                .set(ContentReport::getStatus, resultStatus)
                .set(ContentReport::getHandleRemark, remark)
                .set(ContentReport::getHandledBy, adminId)
                .set(ContentReport::getHandledAt, handledAt)
                .set(ContentReport::getPendingReporterId, null));
        if (updated == 0) {
            throw new BizException(409, "该举报已处理，不可重复处理");
        }

        report.setStatus(resultStatus);
        report.setHandleRemark(remark);
        report.setHandledBy(adminId);
        report.setHandledAt(handledAt);
        report.setPendingReporterId(null);
        if (!adminId.equals(report.getReporterId())) {
            String resultText = STATUS_RESOLVED.equals(resultStatus) ? "已处理完成" : "已驳回";
            eventPublisher.publishEvent(new UserNotificationEvent(
                    report.getReporterId(), NotificationService.TYPE_REPORT, "举报处理结果",
                    "你提交的举报" + resultText + "。处理意见：" + remark,
                    "REPORT", reportId));
        }
        return toVO(report);
    }

    private void requireTarget(String targetType, Long targetId) {
        boolean exists = switch (targetType) {
            case "ARCHIVE" -> archiveMapper.selectById(targetId) != null;
            case "WORK" -> workMapper.selectById(targetId) != null;
            case "COURSE" -> courseMapper.selectById(targetId) != null;
            case "POST" -> postMapper.selectById(targetId) != null;
            default -> false;
        };
        if (!exists) {
            throw new BizException(404, "举报目标不存在");
        }
    }

    private String normalizeTargetType(String targetType) {
        if (targetType == null || targetType.isBlank()) {
            throw new BizException(400, "举报对象类型不能为空");
        }
        String normalized = targetType.trim().toUpperCase(Locale.ROOT);
        if (!TARGET_TYPES.contains(normalized)) {
            throw new BizException(400, "仅支持举报 ARCHIVE、WORK、COURSE 或 POST");
        }
        return normalized;
    }

    private String optionalStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!STATUSES.contains(normalized)) {
            throw new BizException(400, "不支持的举报状态");
        }
        return normalized;
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private BizException duplicatePending() {
        return new BizException(409, "你已提交过该内容的待处理举报，请等待管理员处理");
    }

    private PageResult<ContentReportVO> pageResult(Page<ContentReport> result) {
        List<ContentReportVO> records = result.getRecords().stream().map(this::toVO).toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    private ContentReportVO toVO(ContentReport report) {
        return new ContentReportVO(report.getId(), report.getReporterId(), report.getTargetType(),
                report.getTargetId(), report.getReason(), report.getDescription(), report.getStatus(),
                report.getHandleRemark(), report.getHandledBy(), report.getHandledAt(), report.getCreatedAt());
    }
}
