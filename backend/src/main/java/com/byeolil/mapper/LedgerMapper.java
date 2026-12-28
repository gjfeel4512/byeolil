package com.byeolil.mapper;

import com.byeolil.money.Entry;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface LedgerMapper {

    @Select("""
            SELECT 'CARD' AS source, t.id AS id, 'EXPENSE' AS kind, t.occurred_at AS at, t.amount AS amount,
                   COALESCE(n.category, t.category) AS category, t.merchant AS title, n.memo AS memo
            FROM card_tx t LEFT JOIN card_tx_note n ON n.card_tx_id = t.id
            WHERE t.customer_id = #{customerId} AND t.occurred_at >= #{from} AND t.occurred_at < #{to}
            UNION ALL
            SELECT 'MANUAL', e.id, e.kind, CAST(e.entry_date AS TIMESTAMP), e.amount, e.category, e.title, e.memo
            FROM ledger_entry e
            WHERE e.customer_id = #{customerId} AND CAST(e.entry_date AS TIMESTAMP) >= #{from}
              AND CAST(e.entry_date AS TIMESTAMP) < #{to}
            ORDER BY at DESC, source, id DESC
            """)
    List<Entry> between(@Param("customerId") long customerId, @Param("from") LocalDateTime from,
                        @Param("to") LocalDateTime to);

    @Insert("""
            INSERT INTO ledger_entry (customer_id, kind, entry_date, amount, category, title, memo)
            VALUES (#{customerId}, #{e.kind}, #{date}, #{e.amount}, #{e.category}, #{e.title}, #{e.memo})
            """)
    int insert(@Param("customerId") long customerId, @Param("date") LocalDate date, @Param("e") Entry e);

    @Update("""
            UPDATE ledger_entry SET kind = #{e.kind}, entry_date = #{date}, amount = #{e.amount},
                   category = #{e.category}, title = #{e.title}, memo = #{e.memo}
            WHERE id = #{e.id} AND customer_id = #{customerId}
            """)
    int update(@Param("customerId") long customerId, @Param("date") LocalDate date, @Param("e") Entry e);

    @Delete("DELETE FROM ledger_entry WHERE id = #{id} AND customer_id = #{customerId}")
    int delete(@Param("customerId") long customerId, @Param("id") long id);

    @Select("SELECT COUNT(*) FROM card_tx WHERE id = #{id} AND customer_id = #{customerId}")
    int ownsCard(@Param("customerId") long customerId, @Param("id") long id);

    @Update("""
            MERGE INTO card_tx_note (card_tx_id, category, memo) KEY (card_tx_id)
            VALUES (#{id}, #{category}, #{memo})
            """)
    int saveNote(@Param("id") long id, @Param("category") String category, @Param("memo") String memo);
}
