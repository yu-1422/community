package com.comm.demo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.comm.demo.entity.Repair;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface RepairMapper extends BaseMapper<Repair> {
    @Select("""
            <script>
            SELECT
              *
            FROM repair
            <where>
              <if test="keyword != null and keyword != ''">
                AND (title LIKE CONCAT('%', #{keyword}, '%')
                     OR content LIKE CONCAT('%', #{keyword}, '%'))
              </if>
              <if test="type != null">
                AND type = #{type}
              </if>
              <if test="status != null">
                AND status = #{status}
              </if>
              <if test="userId != null">
                AND user_id = #{userId}
              </if>
              <if test="handlerId != null">
                AND handler_id = #{handlerId}
              </if>
              AND IFNULL(deleted_by_staff, 0) = 0
            </where>
            ORDER BY create_time DESC
            </script>
            """)
    IPage<Repair> selectPageIncludeDeleted(Page<Repair> page,
                                           @Param("keyword") String keyword,
                                           @Param("type") Integer type,
                                           @Param("status") Integer status,
                                           @Param("userId") Long userId,
                                           @Param("handlerId") Long handlerId);
}
