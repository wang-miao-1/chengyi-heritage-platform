package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.RewardRequest;
import com.chengyi.dto.RewardVO;
import com.chengyi.entity.RewardRecord;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.RewardRecordMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 作品打赏服务：使用平台积分进行打赏（非真实支付）
 */
@Service
public class RewardService {

    private static final int[] ALLOWED_AMOUNTS = {10, 20, 50, 100, 200, 500};

    private final RewardRecordMapper rewardRecordMapper;
    private final WorkMapper workMapper;
    private final UserMapper userMapper;
    private final PointsService pointsService;

    public RewardService(RewardRecordMapper rewardRecordMapper, WorkMapper workMapper,
                         UserMapper userMapper, PointsService pointsService) {
        this.rewardRecordMapper = rewardRecordMapper;
        this.workMapper = workMapper;
        this.userMapper = userMapper;
        this.pointsService = pointsService;
    }

    /** 打赏：扣除发送者积分，增加接收者积分，记录打赏。 */
    @Transactional
    public RewardVO reward(Long senderId, RewardRequest request) {
        if (request.workId() == null || request.workId() <= 0) {
            throw new BizException(400, "请指定作品");
        }
        int amount = request.amount() == null ? 0 : request.amount();
        if (amount <= 0) {
            throw new BizException(400, "打赏数量必须大于 0");
        }
        Work work = workMapper.selectById(request.workId());
        if (work == null) {
            throw new BizException(404, "作品不存在");
        }
        if (!"APPROVED".equals(work.getStatus())) {
            throw new BizException(400, "该作品暂不可打赏");
        }
        Long receiverId = work.getUserId();
        if (receiverId == null) {
            throw new BizException(400, "作品作者信息缺失");
        }
        if (senderId.equals(receiverId)) {
            throw new BizException(400, "不能打赏自己的作品");
        }

        String message = request.message() == null ? null : request.message().trim();
        if (message != null && message.length() > 200) {
            throw new BizException(400, "留言不能超过 200 字");
        }

        // 扣减发送者积分
        pointsService.addPoints(senderId, -amount, "打赏作品「" + truncate(work.getTitle()) + "」",
                "REWARD", work.getId());
        // 增加接收者积分
        pointsService.addPoints(receiverId, amount, "收到作品打赏", "REWARD", work.getId());

        RewardRecord record = new RewardRecord();
        record.setSenderId(senderId);
        record.setReceiverId(receiverId);
        record.setWorkId(work.getId());
        record.setAmount(amount);
        record.setMessage(message);
        record.setCreatedAt(LocalDateTime.now());
        rewardRecordMapper.insert(record);

        pointsService.grantBadge(senderId, "REWARD_GIVER");
        return toVO(record);
    }

    /** 某作品收到的打赏列表 */
    public List<RewardVO> byWork(Long workId) {
        return rewardRecordMapper.selectList(Wrappers.<RewardRecord>lambdaQuery()
                        .eq(RewardRecord::getWorkId, workId)
                        .orderByDesc(RewardRecord::getId))
                .stream().map(this::toVO).toList();
    }

    /** 我发出的打赏 */
    public List<RewardVO> sent(Long userId) {
        return rewardRecordMapper.selectList(Wrappers.<RewardRecord>lambdaQuery()
                        .eq(RewardRecord::getSenderId, userId)
                        .orderByDesc(RewardRecord::getId))
                .stream().map(this::toVO).toList();
    }

    /** 我收到的打赏 */
    public List<RewardVO> received(Long userId) {
        return rewardRecordMapper.selectList(Wrappers.<RewardRecord>lambdaQuery()
                        .eq(RewardRecord::getReceiverId, userId)
                        .orderByDesc(RewardRecord::getId))
                .stream().map(this::toVO).toList();
    }

    /** 作品打赏总额 */
    public int totalByWork(Long workId) {
        List<RewardRecord> records = rewardRecordMapper.selectList(Wrappers.<RewardRecord>lambdaQuery()
                .eq(RewardRecord::getWorkId, workId)
                .select(RewardRecord::getAmount));
        return records.stream().mapToInt(r -> r.getAmount() == null ? 0 : r.getAmount()).sum();
    }

    private RewardVO toVO(RewardRecord r) {
        User sender = userMapper.selectById(r.getSenderId());
        Work work = r.getWorkId() == null ? null : workMapper.selectById(r.getWorkId());
        return new RewardVO(r.getId(), r.getSenderId(),
                sender == null ? "未知用户" : sender.getNickname(),
                sender == null ? null : sender.getAvatarUrl(),
                r.getReceiverId(), r.getWorkId(),
                work == null ? null : work.getTitle(),
                r.getAmount() == null ? 0 : r.getAmount(),
                r.getMessage(), r.getCreatedAt());
    }

    private String truncate(String s) {
        if (s == null) return "";
        return s.length() <= 30 ? s : s.substring(0, 30);
    }
}
