package com.eims.api.repository;

import com.eims.api.entity.LeaveRequest;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Integer> {
    List<LeaveRequest> findAllByOrderByIdDesc();
    List<LeaveRequest> findByStatusOrderByIdDesc(String status);
    List<LeaveRequest> findByEmployeeIdOrderByIdDesc(Integer employeeId);
    List<LeaveRequest> findByEmployeeIdOrManagerIdOrderByIdDesc(Integer employeeId, Integer managerId);
    long countByStatusIn(Collection<String> statuses);
    long countByManagerIdAndStatus(Integer managerId, String status);
    long countByEmployeeIdAndStatusIn(Integer employeeId, Collection<String> statuses);

    @Query("SELECT COUNT(lr) FROM LeaveRequest lr WHERE lr.employeeId = :empId "
            + "AND lr.status IN ('PENDING_MANAGER','PENDING_HR','APPROVED') "
            + "AND lr.startDate <= :toDate AND lr.endDate >= :fromDate")
    long countOverlapping(@Param("empId") Integer empId,
                          @Param("fromDate") LocalDate fromDate,
                          @Param("toDate") LocalDate toDate);

    @Query("SELECT COALESCE(SUM(lr.workingDays), 0) FROM LeaveRequest lr "
            + "WHERE lr.employeeId = :empId AND UPPER(lr.leaveType) = UPPER(:code) "
            + "AND YEAR(lr.startDate) = :year AND lr.status IN :statuses")
    int sumWorkingDays(@Param("empId") Integer empId,
                       @Param("code") String code,
                       @Param("year") int year,
                       @Param("statuses") Collection<String> statuses);

    @Query("SELECT COALESCE(SUM(lr.workingDays), 0) FROM LeaveRequest lr "
            + "WHERE lr.employeeId = :empId AND UPPER(lr.leaveType) = 'UNPAID' "
            + "AND lr.status = 'APPROVED' AND lr.startDate BETWEEN :fromDate AND :toDate")
    int sumUnpaidLeaveDays(@Param("empId") Integer empId,
                           @Param("fromDate") LocalDate fromDate,
                           @Param("toDate") LocalDate toDate);

    @Query("SELECT COUNT(DISTINCT lr.employeeId) FROM LeaveRequest lr "
            + "WHERE lr.status = 'APPROVED' AND :today BETWEEN lr.startDate AND lr.endDate")
    long countOnLeaveOn(@Param("today") LocalDate today);
}
