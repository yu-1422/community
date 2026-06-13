package com.comm.demo.test;

import com.comm.demo.DemoApplication;
import com.comm.demo.entity.Repair;
import com.comm.demo.entity.User;
import com.comm.demo.service.RepairService;
import com.comm.demo.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = DemoApplication.class)
public class RepairPaySettlementTest {

    @Autowired
    private RepairService repairService;

    @Autowired
    private UserService userService;

    @Test
    @Transactional
    @Rollback
    public void shouldSettleRepairCostToWorkerBalance() {
        User payer = new User();
        payer.setUsername("payer_" + System.nanoTime());
        payer.setPassword("p");
        payer.setRole(0);
        payer.setStatus(1);
        payer.setBalance(new BigDecimal("100.00"));
        payer.setDeleted(0);
        boolean payerSaved = userService.save(payer);
        assert payerSaved : "创建付款用户失败";
        assert payer.getId() != null : "付款用户ID为空";

        User worker = new User();
        worker.setUsername("worker_" + System.nanoTime());
        worker.setPassword("p");
        worker.setRole(2);
        worker.setStatus(1);
        worker.setBalance(new BigDecimal("10.00"));
        worker.setDeleted(0);
        boolean workerSaved = userService.save(worker);
        assert workerSaved : "创建维修工用户失败";
        assert worker.getId() != null : "维修工用户ID为空";

        BigDecimal cost = new BigDecimal("30.00");

        Repair repair = new Repair();
        repair.setUserId(payer.getId());
        repair.setHandlerId(worker.getId());
        repair.setTitle("测试报修");
        repair.setContent("测试内容");
        repair.setType(1);
        repair.setStatus(2);
        repair.setRepairTime(LocalDateTime.now());
        repair.setCost(cost);
        repair.setPayStatus(0);
        repair.setDeductStatus(0);
        repair.setDeleted(0);
        boolean repairSaved = repairService.save(repair);
        assert repairSaved : "创建报修单失败";
        assert repair.getId() != null : "报修单ID为空";

        boolean paid = repairService.payRepair(repair.getId(), payer.getId());
        assert paid : "支付返回失败";

        User payerAfter = userService.getById(payer.getId());
        User workerAfter = userService.getById(worker.getId());
        assert payerAfter != null : "付款用户查询失败";
        assert workerAfter != null : "维修工用户查询失败";
        assert new BigDecimal("70.00").compareTo(payerAfter.getBalance()) == 0 : "付款用户余额扣款不正确";
        assert new BigDecimal("40.00").compareTo(workerAfter.getBalance()) == 0 : "维修工余额结算不正确";

        Repair repairAfter = repairService.getById(repair.getId());
        assert repairAfter != null : "报修单查询失败";
        assert repairAfter.getPayStatus() != null && repairAfter.getPayStatus() == 1 : "报修单支付状态未更新";
        assert repairAfter.getDeductStatus() != null && repairAfter.getDeductStatus() == 2 : "报修单结算状态未更新";

        boolean paidAgain = repairService.payRepair(repair.getId(), payer.getId());
        assert paidAgain : "重复支付返回失败";

        User payerAgain = userService.getById(payer.getId());
        User workerAgain = userService.getById(worker.getId());
        assert payerAgain != null && payerAgain.getBalance() != null : "付款用户再次查询失败";
        assert workerAgain != null && workerAgain.getBalance() != null : "维修工用户再次查询失败";
        assert new BigDecimal("70.00").compareTo(payerAgain.getBalance()) == 0 : "重复支付导致扣款重复";
        assert new BigDecimal("40.00").compareTo(workerAgain.getBalance()) == 0 : "重复支付导致结算重复";
    }
}

