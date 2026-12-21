package com.eims.api.repository;

import com.eims.api.entity.AttendanceRecord;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendanceRepository extends JpaRepository<AttendanceRecord, Integer> {
    Optional<AttendanceRecord> findByEmployeeIdAndWorkDate(Integer employeeId, LocalDate workDate);
    List<AttendanceRecord> findByWorkDateBetweenOrderByWorkDateDescIdDesc(LocalDate from, LocalDate to);
    List<AttendanceRecord> findByEmployeeIdAndWorkDateBetweenOrderByWorkDateDesc(Integer employeeId, LocalDate from, LocalDate to);
    List<AttendanceRecord> findByWorkDateBeforeAndCheckOutIsNull(LocalDate date);
    long countByEmployeeId(Integer employeeId);
    long countByWorkDate(LocalDate workDate);
    long countByEmployeeIdAndWorkDate(Integer employeeId, LocalDate workDate);

    @Query("SELECT COALESCE(SUM(a.overtimeMinutes), 0) FROM AttendanceRecord a "
            + "WHERE a.employeeId = :empId AND a.workDate BETWEEN :fromDate AND :toDate")
    int sumOvertimeMinutes(@Param("empId") Integer empId,
                           @Param("fromDate") LocalDate fromDate,
                           @Param("toDate") LocalDate toDate);
}
