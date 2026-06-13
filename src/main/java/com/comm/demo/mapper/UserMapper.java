package com.comm.demo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comm.demo.entity.User;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

public interface UserMapper extends BaseMapper<User> {
    @Select({
            "<script>",
            "SELECT id, username, nickname",
            "FROM `user`",
            "WHERE id IN",
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>",
            "#{id}",
            "</foreach>",
            "</script>"
    })
    List<User> selectUsersByIdsIgnoreDeleted(@Param("ids") Collection<Long> ids);
}
