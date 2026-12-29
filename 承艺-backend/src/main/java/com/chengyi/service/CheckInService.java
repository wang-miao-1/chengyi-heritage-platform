package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.CheckInRecordVO;
import com.chengyi.dto.CheckInStatusVO;
import com.chengyi.entity.CheckInRecord;
import com.chengyi.mapper.CheckInRecordMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 每日签到服务：连续签到天数递增，奖励随连续天数提升。
 */
@Service
public class CheckInService {

    private static final int BASE_POINTS = 5;
    private static final int MAX_BONUS = 10;

    private final CheckInRecordMapper checkInMapper;
    private final PointsService pointsService;

    public CheckInService(CheckInRecordMapper checkInMapper, PointsService pointsService) {
        this.checkInMapper = checkInMapper;
        this.pointsService = pointsService;
    }

    @Transactional
    public CheckInStatusVO checkIn(Long userId) {
        LocalDate today = LocalDate.now();
        if (find(userId, today) != null) {
            throw new BizException(409, "今天已经签到过了");
        }
        CheckInRecord yesterday = find(userId, today.minusDays(1));
        int streak = yesterday == null ? 1 : yesterday.getStreakDays() + 1;
        int points = rewardFor(streak);

        CheckInRecord record = new CheckInRecord();
        record.setUserId(userId);
        record.setCheckDate(today);
        record.setStreakDays(streak);
        record.setPointsAwarded(points);
        record.setCreatedAt(java.time.LocalDateTime.now());
        try {
            checkInMapper.insert(record);
        } catch (DuplicateKeyException e) {
            throw new BizException(409, "今天已经签到过了");
        }

        pointsService.addPoints(userId, points, "每日签到（连续 " + streak + " 天）", "CHECKIN", record.getId());
        if (streak >= 7) {
            pointsService.grantBadge(userId, "CHECKIN_7");
        }
        return status(userId);
    }

    public CheckInStatusVO status(Long userId) {
        LocalDate today = LocalDate.now();
        CheckInRecord todayRecord = find(userId, today);
        boolean checkedToday = todayRecord != null;
        int streakDays;
        int todayPoints;
        if (checkedToday) {
            streakDays = todayRecord.getStreakDays();
            todayPoints = todayRecord.getPointsAwarded();
        } else {
            CheckInRecord yesterday = find(userId, today.minusDays(1));
            streakDays = yesterday == null ? 0 : yesterday.getStreakDays();
            todayPoints = 0;
        }
        int nextReward = rewardFor(streakDays + 1);

        Long total = checkInMapper.selectCount(Wrappers.<CheckInRecord>lambdaQuery()
                .eq(CheckInRecord::getUserId, userId));
        List<LocalDate> recent = new ArrayList<>();
        LocalDate start = today.minusDays(6);
        checkInMapper.selectList(Wrappers.<CheckInRecord>lambdaQuery()
                        .eq(CheckInRecord::getUserId, userId)
                        .ge(CheckInRecord::getCheckDate, start)
                        .le(CheckInRecord::getCheckDate, today))
                .forEach(r -> recent.add(r.getCheckDate()));

        return new CheckInStatusVO(checkedToday, streakDays, total == null ? 0 : total,
                todayPoints, nextReward, recent);
    }

    public List<CheckInRecordVO> calendar(Long userId, int year, int month) {
        LocalDate start = LocalDate.of(year, month, 1);
        LocalDate end = start.withDayOfMonth(start.lengthOfMonth());
        return checkInMapper.selectList(Wrappers.<CheckInRecord>lambdaQuery()
                        .eq(CheckInRecord::getUserId, userId)
                        .ge(CheckInRecord::getCheckDate, start)
                        .le(CheckInRecord::getCheckDate, end)
                        .orderByAsc(CheckInRecord::getCheckDate))
                .stream()
                .map(r -> new CheckInRecordVO(r.getCheckDate(), r.getStreakDays(), r.getPointsAwarded()))
                .toList();
    }

    private int rewardFor(int streak) {
        return BASE_POINTS + Math.min(Math.max(streak - 1, 0), MAX_BONUS);
    }

    private CheckInRecord find(Long userId, LocalDate date) {
        return checkInMapper.selectOne(Wrappers.<CheckInRecord>lambdaQuery()
                .eq(CheckInRecord::getUserId, userId)
                .eq(CheckInRecord::getCheckDate, date)
                .last("LIMIT 1"));
    }
}
