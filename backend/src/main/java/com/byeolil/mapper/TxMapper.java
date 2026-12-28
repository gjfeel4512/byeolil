package com.byeolil.mapper;

import com.byeolil.domain.CardTx;
import com.byeolil.domain.DailySpend;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface TxMapper {

    /** 이미 받은 external_id는 건너뛰고, 실제로 저장한 건수를 돌려준다. */
    @Insert("""
            <script>
            INSERT INTO card_tx (external_id, customer_id, occurred_at, amount, category, merchant) VALUES
            <foreach collection="list" item="t" separator=",">
              (#{t.externalId}, #{t.customerId}, #{t.occurredAt}, #{t.amount}, #{t.category}, #{t.merchant})
            </foreach>
            ON CONFLICT DO NOTHING
            </script>
            """)
    int insertAll(@Param("list") List<CardTx> list);

    /** 가족·연인 카드로 본인이 한 결제도 활동으로 센다. 새 카드로 갈아탔다고 '결제가 끊겼다'고 보지 않기 위해서다. */
    @Select("""
            SELECT external_id, customer_id, occurred_at, amount, category, merchant FROM card_tx
            WHERE customer_id = #{customerId} AND occurred_at >= #{from} AND occurred_at < #{to}
            UNION ALL
            SELECT 'shared-' || id, payer_id, paid_at, amount, category, merchant FROM shared_payment
            WHERE payer_id = #{customerId} AND declined IS NULL AND paid_at >= #{from} AND paid_at < #{to}
            ORDER BY occurred_at
            """)
    List<CardTx> findBetween(@Param("customerId") long customerId, @Param("from") LocalDateTime from,
                             @Param("to") LocalDateTime to);

    @Select("""
            SELECT external_id, customer_id, occurred_at, amount, category, merchant FROM card_tx
            WHERE customer_id = #{customerId} AND occurred_at <= #{now}
            ORDER BY occurred_at DESC LIMIT #{limit}
            """)
    List<CardTx> recent(@Param("customerId") long customerId, @Param("now") LocalDateTime now,
                        @Param("limit") int limit);

    @Delete("DELETE FROM daily_spend WHERE spend_date BETWEEN #{from} AND #{to}")
    int deleteDaily(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Insert("""
            INSERT INTO daily_spend (customer_id, spend_date, tx_count, amount)
            SELECT customer_id, CAST(occurred_at AS DATE), COUNT(*), SUM(amount) FROM card_tx
            WHERE occurred_at >= #{from} AND occurred_at < #{toExclusive}
            GROUP BY customer_id, CAST(occurred_at AS DATE)
            """)
    int aggregateDaily(@Param("from") LocalDateTime from, @Param("toExclusive") LocalDateTime toExclusive);

    @Select("""
            SELECT spend_date, tx_count, amount FROM daily_spend
            WHERE customer_id = #{customerId} AND spend_date BETWEEN #{from} AND #{to} ORDER BY spend_date
            """)
    List<DailySpend> daily(@Param("customerId") long customerId, @Param("from") LocalDate from,
                           @Param("to") LocalDate to);
}
