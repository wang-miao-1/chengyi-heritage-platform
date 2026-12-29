package com.chengyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chengyi.entity.CourseQuiz;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface CourseQuizMapper extends BaseMapper<CourseQuiz> {
    @Select("SELECT * FROM course_quiz WHERE id = #{quizId} FOR UPDATE")
    CourseQuiz lockById(@Param("quizId") Long quizId);
}
