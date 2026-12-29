package com.byeolil.mapper;

import com.byeolil.risk.RiskService.Status;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface RiskMapper {

    record Answer(String riskKey, Status status) {
    }

    @Select("SELECT risk_key, status FROM risk_answer WHERE customer_id = #{customerId}")
    List<Answer> find(long customerId);

    @Update("""
            MERGE INTO risk_answer (customer_id, risk_key, status) KEY (customer_id, risk_key)
            VALUES (#{customerId}, #{key}, #{status})
            """)
    int save(@Param("customerId") long customerId, @Param("key") String key, @Param("status") Status status);

    @Delete("DELETE FROM risk_answer WHERE customer_id = #{customerId} AND risk_key = #{key}")
    int delete(@Param("customerId") long customerId, @Param("key") String key);
}
