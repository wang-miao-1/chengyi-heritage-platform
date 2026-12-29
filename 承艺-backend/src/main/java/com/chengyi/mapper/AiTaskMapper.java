package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.entity.AiTask;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;

/** AI 任务数据访问；配额预占使用原子 SQL，结算由任务条件更新与事务共同保证。 */
@Mapper
public interface AiTaskMapper extends BaseMapper<AiTask> {

    @Insert("""
            INSERT INTO ai_quota_daily(user_id, quota_date, success_count, reserved_count)
            SELECT #{userId}, #{quotaDate}, 0, 0
            WHERE NOT EXISTS (
                SELECT 1 FROM ai_quota_daily
                WHERE user_id = #{userId} AND quota_date = #{quotaDate}
            )
            """)
    int ensureQuotaRow(@Param("userId") Long userId, @Param("quotaDate") LocalDate quotaDate);

    @Update("""
            UPDATE ai_quota_daily
            SET reserved_count = reserved_count + 1
            WHERE user_id = #{userId} AND quota_date = #{quotaDate}
              AND success_count + reserved_count < #{quota}
            """)
    int reserveQuota(@Param("userId") Long userId, @Param("quotaDate") LocalDate quotaDate,
                     @Param("quota") int quota);

    /** 今日已用配额（成功 + 预占），无记录时返回 0。 */
    @Select("""
            SELECT COALESCE(SUM(success_count + reserved_count), 0)
            FROM ai_quota_daily
            WHERE user_id = #{userId} AND quota_date = #{quotaDate}
            """)
    int todayUsage(@Param("userId") Long userId, @Param("quotaDate") LocalDate quotaDate);

    @Update("""
            UPDATE ai_quota_daily
            SET reserved_count = CASE WHEN reserved_count > 0 THEN reserved_count - 1 ELSE 0 END
            WHERE user_id = #{userId} AND quota_date = #{quotaDate}
            """)
    int releaseQuota(@Param("userId") Long userId, @Param("quotaDate") LocalDate quotaDate);

    @Update("""
            UPDATE ai_task
            SET quota_state = #{quotaState}
            WHERE id = #{taskId} AND quota_state = 'RESERVED'
            """)
    int markQuotaSettled(@Param("taskId") Long taskId, @Param("quotaState") String quotaState);

    @Update("""
            UPDATE ai_quota_daily
            SET reserved_count = CASE WHEN reserved_count > 0 THEN reserved_count - 1 ELSE 0 END,
                success_count = success_count + #{successIncrement}
            WHERE user_id = #{userId} AND quota_date = #{quotaDate}
            """)
    int settleQuota(@Param("userId") Long userId, @Param("quotaDate") LocalDate quotaDate,
                    @Param("successIncrement") int successIncrement);

    @Update("""
            UPDATE ai_task
            SET status = 'PENDING', error_msg = NULL, result_json = NULL, output_text = NULL,
                duration_ms = NULL, tokens = NULL, finished_at = NULL, retryable = 0,
                quota_date = #{quotaDate}, quota_state = 'RESERVED'
            WHERE id = #{taskId} AND user_id = #{userId}
              AND status IN ('FAILED', 'CANCELED')
            """)
    int claimRetry(@Param("taskId") Long taskId, @Param("userId") Long userId,
                   @Param("quotaDate") LocalDate quotaDate);
}
