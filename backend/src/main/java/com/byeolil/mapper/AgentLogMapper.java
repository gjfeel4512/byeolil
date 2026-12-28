package com.byeolil.mapper;

import com.byeolil.agent.Route;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface AgentLogMapper {

    record Row(long id, String conversation, LocalDateTime askedAt, String question, String answer, Route route,
               String tools, String actions, long millis) {
    }

    record Stat(Route route, long count, long avgMillis) {
    }

    @Insert("""
            INSERT INTO agent_log (conversation, customer_id, asked_at, question, answer, route, tools, actions, millis)
            VALUES (#{r.conversation}, #{customerId}, #{r.askedAt}, #{r.question}, #{r.answer}, #{r.route}, #{r.tools},
                    #{r.actions}, #{r.millis})
            """)
    int insert(@Param("customerId") long customerId, @Param("r") Row r);

    @Select("""
            <script>
            SELECT id, conversation, asked_at, question, answer, route, tools, actions, millis FROM agent_log
            <if test="route != null">WHERE route = #{route}</if>
            ORDER BY id DESC LIMIT #{limit}
            </script>
            """)
    List<Row> find(@Param("route") Route route, @Param("limit") int limit);

    @Select("""
            SELECT route, COUNT(*) AS count, CAST(AVG(millis) AS BIGINT) AS avg_millis FROM agent_log
            GROUP BY route ORDER BY count DESC, route
            """)
    List<Stat> stats();

    @Delete("DELETE FROM agent_log WHERE customer_id = #{customerId}")
    int deleteByCustomer(long customerId);

    @Delete("DELETE FROM agent_log WHERE asked_at < #{before}")
    int deleteBefore(LocalDateTime before);
}
