package com.comm.demo.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("service_apply")
public class ServiceApply {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long serviceId; // 服务ID
    private String serviceName; // 服务名称
    private Integer categoryId; // 分类ID
    private String categoryName; // 分类名称
    private Long userId; // 申请人ID
    private String applyUserName; // 申请人姓名
    private String contactName; // 联系人姓名
    private String contactPhone; // 联系人电话
    private String contactAddress; // 联系人地址
    private String applyContent; // 申请内容
    private Long handlerId; // 处理人ID
    private BigDecimal cost;
    private Integer status; // 申请状态：0-待处理，1-已处理，2-待支付，3-已完成
    @TableField("deduct_status")
    private Integer deductStatus; // 扣费状态：0-未扣，1-已扣
    private Integer payStatus; // 支付状态：0-未支付，1-已支付
    private LocalDateTime payTime; // 支付时间
    private String remark; // 备注
    @TableField(value = "deleted", fill = FieldFill.INSERT)
    @TableLogic
    private Integer deleted;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    // Manual getter and setter methods (temporary fix for Lombok issue)
    public String getApplyUserName() {
        return applyUserName;
    }

    public Integer getStatus() {
        return status;
    }

    public Long getServiceId() {
        return serviceId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getServiceName() {
        return serviceName;
    }

    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    public Integer getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Integer categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    // Additional setter methods
    public void setId(Long id) {
        this.id = id;
    }

    public void setServiceId(Long serviceId) {
        this.serviceId = serviceId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setApplyUserName(String applyUserName) {
        this.applyUserName = applyUserName;
    }

    public void setContactName(String contactName) {
        this.contactName = contactName;
    }

    public void setContactPhone(String contactPhone) {
        this.contactPhone = contactPhone;
    }

    public void setContactAddress(String contactAddress) {
        this.contactAddress = contactAddress;
    }

    public void setApplyContent(String applyContent) {
        this.applyContent = applyContent;
    }

    public Long getHandlerId() {
        return handlerId;
    }

    public void setHandlerId(Long handlerId) {
        this.handlerId = handlerId;
    }

    public void setCost(BigDecimal cost) {
        this.cost = cost;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public BigDecimal getCost() {
        return cost;
    }

    public Integer getPayStatus() {
        return payStatus;
    }

    public void setPayStatus(Integer payStatus) {
        this.payStatus = payStatus;
    }

    public Integer getDeductStatus() {
        return deductStatus;
    }

    public void setDeductStatus(Integer deductStatus) {
        this.deductStatus = deductStatus;
    }

    public LocalDateTime getPayTime() {
        return payTime;
    }

    public void setPayTime(LocalDateTime payTime) {
        this.payTime = payTime;
    }

    public Integer getDeleted() {
        return deleted;
    }

    public void setDeleted(Integer deleted) {
        this.deleted = deleted;
    }

    public Long getId() {
        return id;
    }
}
