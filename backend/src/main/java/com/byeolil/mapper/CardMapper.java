package com.byeolil.mapper;

import com.byeolil.card.Payment;
import com.byeolil.card.SharedCard;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface CardMapper {

    record Event(LocalDateTime at, long actorId, String message) {
    }

    String COLS = "id, kind, owner_id, partner_id, status, suspended, monthly_limit";

    @Select("SELECT " + COLS + """
             FROM shared_card
            WHERE (owner_id = #{customerId} OR partner_id = #{customerId}) AND status <> 'ENDED' ORDER BY id
            """)
    List<SharedCard> open(long customerId);

    /** 결제, 한도 변경, 정산, 해지를 카드 단위로 직렬화한다. */
    @Select("SELECT " + COLS + " FROM shared_card WHERE id = #{id} FOR UPDATE")
    SharedCard lock(long id);

    @Insert("""
            INSERT INTO shared_card (kind, owner_id, partner_id, status, open_key, monthly_limit)
            VALUES (#{c.kind}, #{c.ownerId}, #{c.partnerId}, #{c.status}, #{key}, #{c.monthlyLimit})
            ON CONFLICT DO NOTHING
            """)
    int insert(@Param("c") SharedCard c, @Param("key") String key);

    @Select("SELECT " + COLS + " FROM shared_card WHERE open_key = #{key}")
    SharedCard findOpen(String key);

    @Update("UPDATE shared_card SET status = 'ACTIVE' WHERE id = #{id}")
    int activate(long id);

    @Update("UPDATE shared_card SET status = 'ENDED', open_key = NULL WHERE id = #{id}")
    int end(long id);

    @Update("UPDATE shared_card SET suspended = #{suspended}, monthly_limit = #{limit} WHERE id = #{id}")
    int control(@Param("id") long id, @Param("suspended") boolean suspended, @Param("limit") Long limit);

    @Insert("""
            INSERT INTO shared_payment (card_id, payer_id, paid_at, amount, category, merchant, declined)
            VALUES (#{cardId}, #{payerId}, #{paidAt}, #{amount}, #{category}, #{merchant}, #{declined})
            """)
    int pay(Payment p);

    @Select("SELECT * FROM shared_payment WHERE card_id = #{cardId} AND paid_at <= #{now} "
            + "ORDER BY paid_at DESC, id DESC LIMIT 30")
    List<Payment> payments(@Param("cardId") long cardId, @Param("now") LocalDateTime now);

    @Select("""
            SELECT COALESCE(SUM(amount), 0) FROM shared_payment
            WHERE card_id = #{cardId} AND declined IS NULL AND paid_at >= #{from} AND paid_at <= #{now}
            """)
    long spent(@Param("cardId") long cardId, @Param("from") LocalDateTime from, @Param("now") LocalDateTime now);

    @Select("""
            SELECT * FROM shared_payment
            WHERE card_id = #{cardId} AND declined IS NULL AND NOT settled AND paid_at <= #{now}
            """)
    List<Payment> unsettled(@Param("cardId") long cardId, @Param("now") LocalDateTime now);

    @Update("""
            UPDATE shared_payment SET settled = TRUE
            WHERE card_id = #{cardId} AND declined IS NULL AND NOT settled AND paid_at <= #{now}
            """)
    int settle(@Param("cardId") long cardId, @Param("now") LocalDateTime now);

    @Insert("INSERT INTO shared_event (card_id, actor_id, at, message) VALUES (#{cardId}, #{actorId}, #{at}, #{message})")
    int addEvent(@Param("cardId") long cardId, @Param("actorId") long actorId, @Param("at") LocalDateTime at,
                 @Param("message") String message);

    @Select("SELECT at, actor_id, message FROM shared_event WHERE card_id = #{cardId} ORDER BY id DESC LIMIT 30")
    List<Event> events(long cardId);

    @Delete("DELETE FROM shared_payment WHERE paid_at >= #{at}")
    int deletePaymentsFrom(LocalDateTime at);

    @Delete("DELETE FROM shared_event WHERE at >= #{at}")
    int deleteEventsFrom(LocalDateTime at);
}
