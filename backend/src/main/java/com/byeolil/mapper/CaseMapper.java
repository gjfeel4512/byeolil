package com.byeolil.mapper;

import com.byeolil.domain.CaseEvent;
import com.byeolil.domain.CaseStatus;
import com.byeolil.domain.Notification;
import com.byeolil.domain.RuleCode;
import com.byeolil.domain.SafetyCase;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface CaseMapper {

    String COLS = "id, customer_id, base_date, code, reason, status, opened_at, due_at, closed_at";

    /** 진행 중인 건이 있으면 UNIQUE(active_customer_id)에 걸려 0을 돌려준다. */
    @Insert("""
            INSERT INTO safety_case (customer_id, active_customer_id, base_date, code, reason, status, opened_at, due_at)
            VALUES (#{customerId}, #{customerId}, #{baseDate}, #{code}, #{reason}, 'SELF_CHECK', #{now}, #{dueAt})
            ON CONFLICT DO NOTHING
            """)
    int open(@Param("customerId") long customerId, @Param("baseDate") LocalDate baseDate, @Param("code") RuleCode code,
             @Param("reason") String reason, @Param("now") LocalDateTime now, @Param("dueAt") LocalDateTime dueAt);

    @Select("SELECT " + COLS + " FROM safety_case WHERE active_customer_id = #{customerId}")
    SafetyCase findActive(long customerId);

    @Select("SELECT " + COLS + " FROM safety_case WHERE id = #{id}")
    SafetyCase find(long id);

    @Select("SELECT " + COLS + " FROM safety_case WHERE customer_id = #{customerId} ORDER BY id DESC LIMIT 50")
    List<SafetyCase> findByCustomer(long customerId);

    @Select("SELECT " + COLS + " FROM safety_case ORDER BY id DESC LIMIT 200")
    List<SafetyCase> findRecent();

    @Select("SELECT " + COLS + " FROM safety_case WHERE status = 'SELF_CHECK' AND due_at <= #{now} ORDER BY id")
    List<SafetyCase> findOverdue(LocalDateTime now);

    @Select("""
            SELECT COUNT(*) FROM safety_case WHERE customer_id = #{customerId} AND code = #{code}
            AND (base_date = #{baseDate} OR closed_at > #{since})
            """)
    int countRecent(@Param("customerId") long customerId, @Param("code") RuleCode code,
                    @Param("baseDate") LocalDate baseDate, @Param("since") LocalDateTime since);

    /** 상태가 from일 때만 바꾼다. 동시에 두 요청이 와도 한쪽만 1을 받는다. */
    @Update("UPDATE safety_case SET status = #{to} WHERE id = #{id} AND status = #{from}")
    int transition(@Param("id") long id, @Param("from") CaseStatus from, @Param("to") CaseStatus to);

    @Update("""
            UPDATE safety_case SET status = #{to}, closed_at = #{now}, active_customer_id = NULL
            WHERE id = #{id} AND status = #{from}
            """)
    int close(@Param("id") long id, @Param("from") CaseStatus from, @Param("to") CaseStatus to,
              @Param("now") LocalDateTime now);

    @Insert("INSERT INTO case_event (case_id, at, message) VALUES (#{caseId}, #{at}, #{message})")
    int addEvent(CaseEvent e);

    @Select("SELECT case_id, at, message FROM case_event WHERE case_id = #{caseId} ORDER BY id")
    List<CaseEvent> events(long caseId);

    @Insert("""
            INSERT INTO notification (case_id, idem_key, recipient, phone, body, status, next_attempt_at)
            VALUES (#{caseId}, #{key}, #{recipient}, #{phone}, #{body}, 'PENDING', #{now})
            ON CONFLICT DO NOTHING
            """)
    int enqueue(@Param("caseId") long caseId, @Param("key") String key, @Param("recipient") String recipient,
                @Param("phone") String phone, @Param("body") String body, @Param("now") LocalDateTime now);

    @Select("SELECT * FROM notification WHERE case_id = #{caseId} ORDER BY id")
    List<Notification> notifications(long caseId);

    @Select("SELECT * FROM notification WHERE status = 'PENDING' AND next_attempt_at <= #{now} ORDER BY id")
    List<Notification> due(LocalDateTime now);

    @Update("""
            UPDATE notification SET status = 'SENT', attempts = attempts + 1, sent_at = #{now}, last_error = NULL
            WHERE id = #{id}
            """)
    int markSent(@Param("id") long id, @Param("now") LocalDateTime now);

    @Update("""
            UPDATE notification SET status = #{status}, attempts = attempts + 1, next_attempt_at = #{next},
            last_error = #{error} WHERE id = #{id}
            """)
    int markFailed(@Param("id") long id, @Param("status") String status, @Param("next") LocalDateTime next,
                   @Param("error") String error);

    @Delete("DELETE FROM notification")
    int deleteNotifications();

    @Delete("DELETE FROM case_event")
    int deleteEvents();

    @Delete("DELETE FROM safety_case")
    int deleteCases();
}
