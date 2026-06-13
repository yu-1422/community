package com.comm.demo.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.math.BigDecimal;

@Data
@TableName("repair")
public class Repair {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String title;
    private String content;
    private Integer type;
    private Integer status;
    private LocalDateTime repairTime;
    private Long handlerId;
    private String notes;
    private String cancelReason;
    private String images;
    private BigDecimal cost;
    private String completeImages;
    private Integer payStatus;
    private LocalDateTime payTime;
    private Integer deductStatus;
    private Integer deleted;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(exist = false)
    private String worker;
    
    @TableField(exist = false)
    private String repairPerson;

    @TableField(exist = false)
    private String phone;
}
