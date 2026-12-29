package com.chengyi.service;

import com.chengyi.common.BizException;
import com.chengyi.entity.SiteVisit;
import com.chengyi.mapper.SiteVisitMapper;
import com.chengyi.security.CurrentUser;
import com.chengyi.security.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Set;

@Service
public class VisitStatsService {

    private static final Set<String> CONTENT_TYPES = Set.of("ARCHIVE", "WORK", "POST");
    private final SiteVisitMapper visitMapper;

    public VisitStatsService(SiteVisitMapper visitMapper) {
        this.visitMapper = visitMapper;
    }

    public void recordContent(String targetType, Long targetId, HttpServletRequest request) {
        if (!CONTENT_TYPES.contains(targetType) || targetId == null) {
            throw new BizException("访问目标不合法");
        }
        record(targetType, targetId, null, request);
    }

    public void recordPage(String path, HttpServletRequest request) {
        String value = path == null ? "" : path.trim();
        if (!value.startsWith("/") || value.startsWith("//") || value.contains("://")
                || value.contains("\r") || value.contains("\n")) {
            throw new BizException("仅支持记录站内页面路径");
        }
        record("PAGE", null, value, request);
    }

    private void record(String type, Long targetId, String path, HttpServletRequest request) {
        CurrentUser user = UserContext.get();
        SiteVisit visit = new SiteVisit();
        visit.setTargetType(type);
        visit.setTargetId(targetId);
        visit.setPagePath(path);
        visit.setUserId(user == null ? null : user.id());
        visit.setVisitorHash(visitorHash(user, request));
        visitMapper.insert(visit);
    }

    /** 仅保存 SHA-256 访客摘要，原始 IP 与 User-Agent 不落库。 */
    private String visitorHash(CurrentUser user, HttpServletRequest request) {
        String source = user != null ? "USER:" + user.id()
                : request.getRemoteAddr() + "|" + String.valueOf(request.getHeader("User-Agent"));
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(source.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new BizException("访问统计暂不可用");
        }
    }
}
