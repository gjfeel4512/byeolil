package com.byeolil.mapper;

import com.byeolil.money.Account;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface MoneyMapper {

    @Select("SELECT id, customer_id, type, name, balance, institution, rate, matures_on, bank_code, "
            + "bank_key, synced_at FROM account "
            + "WHERE customer_id = #{customerId} ORDER BY id")
    List<Account> accounts(long customerId);

    @Insert("""
            INSERT INTO account (customer_id, type, name, balance, institution, rate, matures_on,
                                 bank_code, bank_key, synced_at)
            VALUES (#{customerId}, #{type}, #{name}, #{balance}, #{institution}, #{rate}, #{maturesOn},
                    #{bankCode}, #{bankKey}, #{syncedAt})
            """)
    int insert(Account a);

    @Insert("""
            INSERT INTO account (customer_id, type, name, balance)
            VALUES (#{customerId}, #{type}, #{name}, #{balance}) ON CONFLICT DO NOTHING
            """)
    int insertIfAbsent(Account a);

    @Update("""
            UPDATE account SET type = #{type}, name = #{name}, balance = #{balance},
                   institution = #{institution}, rate = #{rate}, matures_on = #{maturesOn},
                   synced_at = #{syncedAt}
            WHERE id = #{id} AND customer_id = #{customerId}
            """)
    int update(Account a);

    /** 연결을 끊는다. 자산은 직접 적은 것으로 남는다. */
    @Update("""
            UPDATE account SET bank_code = NULL, bank_key = NULL, synced_at = NULL
            WHERE customer_id = #{customerId} AND bank_code = #{bankCode}
            """)
    int unlink(@Param("customerId") long customerId, @Param("bankCode") String bankCode);

    @Delete("DELETE FROM account WHERE id = #{id} AND customer_id = #{customerId}")
    int delete(@Param("customerId") long customerId, @Param("id") long id);

    @Insert("""
            INSERT INTO account_change (account_id, changed_at, before_balance, after_balance)
            VALUES (#{id}, #{at}, #{before}, #{after})
            """)
    int insertChange(@Param("id") long id, @Param("at") LocalDateTime at, @Param("before") long before,
                     @Param("after") long after);

    @Select("""
            SELECT changed_at, before_balance, after_balance FROM account_change
            WHERE account_id = #{id} ORDER BY id DESC LIMIT 10
            """)
    @ConstructorArgs({@Arg(column = "changed_at", javaType = LocalDateTime.class),
            @Arg(column = "before_balance", javaType = long.class), @Arg(column = "after_balance", javaType = long.class)})
    List<Account.Change> changes(long id);

    @Select("SELECT amount FROM budget WHERE customer_id = #{customerId}")
    Long budget(long customerId);

    @Update("UPDATE budget SET amount = #{amount} WHERE customer_id = #{customerId}")
    int updateBudget(@Param("customerId") long customerId, @Param("amount") long amount);

    @Insert("INSERT INTO budget (customer_id, amount) VALUES (#{customerId}, #{amount}) ON CONFLICT DO NOTHING")
    int insertBudget(@Param("customerId") long customerId, @Param("amount") long amount);
}
