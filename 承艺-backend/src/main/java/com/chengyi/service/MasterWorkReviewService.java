package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.MasterReviewWorkVO;
import com.chengyi.dto.MasterWorkReviewRequest;
import com.chengyi.dto.MasterWorkReviewVO;
import com.chengyi.entity.MasterWorkReview;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.MasterWorkReviewMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import com.chengyi.security.CurrentUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MasterWorkReviewService {
    private final MasterWorkReviewMapper reviewMapper;
    private final WorkMapper workMapper;
    private final UserMapper userMapper;
    private final ApplicationEventPublisher eventPublisher;

    public MasterWorkReviewService(MasterWorkReviewMapper reviewMapper, WorkMapper workMapper,
                                   UserMapper userMapper, ApplicationEventPublisher eventPublisher) {
        this.reviewMapper = reviewMapper;
        this.workMapper = workMapper;
        this.userMapper = userMapper;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public MasterWorkReviewVO upsert(CurrentUser currentUser, Long workId, MasterWorkReviewRequest request) {
        requireMaster(currentUser);
        Work work = requireApprovedWork(workId);
        MasterWorkReview review = reviewMapper.selectOne(Wrappers.<MasterWorkReview>lambdaQuery()
                .eq(MasterWorkReview::getWorkId, workId)
                .eq(MasterWorkReview::getMasterUserId, currentUser.id())
                .last("LIMIT 1"));
        boolean creating = review == null;
        LocalDateTime now = LocalDateTime.now();
        if (creating) {
            review = new MasterWorkReview();
            review.setWorkId(work.getId());
            review.setMasterUserId(currentUser.id());
            review.setCreatedAt(now);
        }
        review.setCraftsmanshipScore(request.craftsmanshipScore());
        review.setCulturalExpressionScore(request.culturalExpressionScore());
        review.setCreativityScore(request.creativityScore());
        review.setCompletenessScore(request.completenessScore());
        review.setTotalScore((request.craftsmanshipScore() + request.culturalExpressionScore()
                + request.creativityScore() + request.completenessScore() + 2) / 4);
        review.setReviewComment(request.comment().trim());
        review.setUpdatedAt(now);
        if (creating) {
            reviewMapper.insert(review);
        } else {
            reviewMapper.updateById(review);
        }
        if (!work.getUserId().equals(currentUser.id())) {
            eventPublisher.publishEvent(new UserNotificationEvent(work.getUserId(), "MASTER_REVIEW",
                    "作品收到传承人复核", "你的作品《" + work.getTitle() + "》已收到传承人复核，可查看评分与意见。",
                    "WORK", workId));
        }
        return toReviewVOs(List.of(review), false).get(0);
    }

    public List<MasterReviewWorkVO> pendingWorks(CurrentUser currentUser) {
        requireMaster(currentUser);
        Set<Long> reviewedWorkIds = reviewMapper.selectList(Wrappers.<MasterWorkReview>lambdaQuery()
                        .select(MasterWorkReview::getWorkId)
                        .eq(MasterWorkReview::getMasterUserId, currentUser.id()))
                .stream().map(MasterWorkReview::getWorkId).collect(Collectors.toSet());
        List<Work> works = workMapper.selectList(Wrappers.<Work>lambdaQuery()
                .eq(Work::getStatus, WorkService.STATUS_APPROVED)
                .isNotNull(Work::getImageFileId)
                .isNotNull(Work::getTitle)
                .ne(Work::getTitle, "")
                .isNotNull(Work::getImageUrl)
                .ne(Work::getImageUrl, "")
                .orderByDesc(Work::getId));
        List<Work> pending = works.stream()
                .filter(work -> work.getUserId() != null && work.getTitle() != null && work.getImageUrl() != null)
                .filter(work -> !work.getTitle().isBlank() && !work.getImageUrl().isBlank())
                .filter(work -> !reviewedWorkIds.contains(work.getId()))
                .toList();
        if (pending.isEmpty()) {
            return List.of();
        }
        Map<Long, String> ownerNames = userMapper.selectBatchIds(pending.stream()
                        .map(Work::getUserId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(User::getId, User::getNickname));
        return pending.stream().map(work -> new MasterReviewWorkVO(work.getId(), work.getTitle(),
                work.getImageUrl(), work.getDescription(), work.getCraftStory(), work.getUserId(),
                ownerNames.get(work.getUserId()), work.getCreatedAt())).toList();
    }

    public List<MasterWorkReviewVO> mine(CurrentUser currentUser) {
        requireMaster(currentUser);
        return toReviewVOs(reviewMapper.selectList(Wrappers.<MasterWorkReview>lambdaQuery()
                .eq(MasterWorkReview::getMasterUserId, currentUser.id())
                .orderByDesc(MasterWorkReview::getUpdatedAt)
                .orderByDesc(MasterWorkReview::getId)), false);
    }

    public List<MasterWorkReviewVO> publicReviews(Long workId) {
        requireApprovedWork(workId);
        List<MasterWorkReview> reviews = reviewMapper.selectList(Wrappers.<MasterWorkReview>lambdaQuery()
                .eq(MasterWorkReview::getWorkId, workId)
                .orderByDesc(MasterWorkReview::getUpdatedAt)
                .orderByDesc(MasterWorkReview::getId));
        return toReviewVOs(reviews, true);
    }

    private Work requireApprovedWork(Long workId) {
        Work work = workMapper.selectById(workId);
        if (work == null || !WorkService.STATUS_APPROVED.equals(work.getStatus())) {
            throw new BizException(404, "作品不存在或尚未公开");
        }
        return work;
    }

    private void requireMaster(CurrentUser currentUser) {
        if (!"MASTER".equals(currentUser.role())) {
            throw new BizException(403, "仅传承人可复核作品");
        }
    }

    private List<MasterWorkReviewVO> toReviewVOs(List<MasterWorkReview> reviews, boolean approvedOnly) {
        if (reviews.isEmpty()) {
            return List.of();
        }
        Set<Long> workIds = reviews.stream().map(MasterWorkReview::getWorkId).collect(Collectors.toSet());
        Map<Long, Work> works = workMapper.selectBatchIds(workIds).stream()
                .collect(Collectors.toMap(Work::getId, Function.identity()));
        Set<Long> masterIds = reviews.stream().map(MasterWorkReview::getMasterUserId).collect(Collectors.toSet());
        Map<Long, User> masters = masterIds.isEmpty() ? Map.of() : userMapper.selectBatchIds(masterIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        List<MasterWorkReviewVO> result = new java.util.ArrayList<>();
        for (MasterWorkReview review : reviews) {
            Work work = works.get(review.getWorkId());
            if (approvedOnly && (work == null || !WorkService.STATUS_APPROVED.equals(work.getStatus()))) {
                continue;
            }
            User master = masters.get(review.getMasterUserId());
            result.add(new MasterWorkReviewVO(review.getId(), review.getWorkId(),
                    work == null ? null : work.getTitle(), work == null ? null : work.getImageUrl(),
                    work == null ? null : work.getStatus(), review.getMasterUserId(),
                    master == null ? null : master.getNickname(), master == null ? null : master.getAvatarUrl(),
                    review.getCraftsmanshipScore(), review.getCulturalExpressionScore(),
                    review.getCreativityScore(), review.getCompletenessScore(), review.getTotalScore(),
                    review.getReviewComment(), review.getCreatedAt(), review.getUpdatedAt()));
        }
        return result;
    }
}
