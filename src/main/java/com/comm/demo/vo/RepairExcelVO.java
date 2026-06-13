package com.comm.demo.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class RepairExcelVO {
    @ExcelProperty("ID")
    private Long id;

    @ExcelProperty("维修标题")
    private String title;

    @ExcelProperty("维修内容")
    private String content;

    @ExcelProperty("维修费用")
    private BigDecimal cost;

    @ExcelProperty("状态")
    private String statusText;

    @ExcelProperty("类型")
    private String typeText;

    @ExcelProperty("报修时间")
    private String createTimeText;

    @ExcelProperty("预约时间")
    private String repairTimeText;

    // Manual getter and setter methods (temporary fix for Lombok issue)
    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public BigDecimal getCost() {
        return cost;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public void setCost(BigDecimal cost) {
        this.cost = cost;
    }

    public void setStatusText(String statusText) {
        this.statusText = statusText;
    }

    public void setTypeText(String typeText) {
        this.typeText = typeText;
    }

    public void setCreateTimeText(String createTimeText) {
        this.createTimeText = createTimeText;
    }

    public void setRepairTimeText(String repairTimeText) {
        this.repairTimeText = repairTimeText;
    }
}
