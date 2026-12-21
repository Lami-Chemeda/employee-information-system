package com.eims.api.repository;

import com.eims.api.entity.LeaveBalanceTx;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LeaveBalanceTxRepository extends JpaRepository<LeaveBalanceTx, Long> {
    List<LeaveBalanceTx> findTop500ByOrderByIdDesc();
    List<LeaveBalanceTx> findByEmployeeIdOrderByIdDesc(Integer employeeId);

    @Query("SELECT COALESCE(SUM(tx.deltaDays), 0) FROM LeaveBalanceTx tx "
            + "WHERE tx.employeeId = :empId AND UPPER(tx.leaveType) = UPPER(:code) "
            + "AND tx.leaveYear = :year AND tx.txType IN ('ACCRUAL','CARRY_FORWARD','MANUAL_ADJUSTMENT')")
    int sumAdjustments(@Param("empId") Integer empId, @Param("code") String code, @Param("year") int year);
}
