package com.comm.demo.dto;

import lombok.Data;

/**
 * 服务申请状态更新DTO
 */
@Data
public class ServiceApplyStatusUpdateDTO {
    private Integer status;
    private String remark;

    // Manual getter methods (temporary fix for Lombok issue)
    public Integer getStatus() {
        return status;
    }

    public String getRemark() {
        return remark;
    }
}
