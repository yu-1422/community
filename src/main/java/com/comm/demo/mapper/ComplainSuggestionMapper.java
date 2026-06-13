package com.comm.demo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.comm.demo.entity.ComplainSuggestion;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface ComplainSuggestionMapper extends BaseMapper<ComplainSuggestion> {
    @Select("""
            <script>
            SELECT
              *
            FROM complain_suggestion
            <where>
              <if test="title != null and title != ''">
                AND title LIKE CONCAT('%', #{title}, '%')
              </if>
              <if test="status != null">
                AND status = #{status}
              </if>
              <if test="userId != null">
                AND user_id = #{userId}
              </if>
            </where>
            ORDER BY create_time DESC
            </script>
            """)
    IPage<ComplainSuggestion> selectPageIncludeDeleted(Page<ComplainSuggestion> page,
                                                      @Param("title") String title,
                                                      @Param("status") Integer status,
                                                      @Param("userId") Long userId);

    @Select("SELECT * FROM complain_suggestion WHERE id = #{id}")
    ComplainSuggestion selectByIdIncludeDeleted(@Param("id") Long id);

    @Delete("DELETE FROM complain_suggestion WHERE id = #{id}")
    int hardDeleteById(@Param("id") Long id);
}
