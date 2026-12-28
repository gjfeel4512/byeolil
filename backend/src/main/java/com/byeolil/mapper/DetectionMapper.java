package com.byeolil.mapper;

import com.byeolil.domain.Detection;
import com.byeolil.domain.Label;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface DetectionMapper {

    @Insert("""
            INSERT INTO detection (customer_id, base_date, method, code, score, reason)
            VALUES (#{customerId}, #{baseDate}, #{method}, #{code}, #{score}, #{reason})
            """)
    int insert(Detection d);

    @Delete("""
            DELETE FROM detection WHERE method = #{method} AND customer_id = #{customerId}
            AND base_date BETWEEN #{from} AND #{to}
            """)
    int deleteForCustomer(@Param("method") String method, @Param("customerId") long customerId,
                          @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Delete("DELETE FROM detection WHERE method = #{method} AND base_date BETWEEN #{from} AND #{to}")
    int deleteRange(@Param("method") String method, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Select("""
            SELECT customer_id, base_date, method, code, score, reason FROM detection
            WHERE method = #{method} AND base_date BETWEEN #{from} AND #{to}
            """)
    List<Detection> find(@Param("method") String method, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Insert("""
            INSERT INTO anomaly_label (customer_id, type, start_date, end_date)
            VALUES (#{customerId}, #{type}, #{startDate}, #{endDate}) ON CONFLICT DO NOTHING
            """)
    int insertLabel(Label l);

    @Select("SELECT * FROM anomaly_label ORDER BY customer_id, start_date")
    List<Label> labels();
}
