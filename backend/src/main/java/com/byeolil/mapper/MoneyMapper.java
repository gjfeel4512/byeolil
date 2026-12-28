package com.byeolil.mapper;

import com.byeolil.money.Account;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface MoneyMapper {

    @Select("SELECT id, customer_id, type, name, balance FROM account WHERE customer_id = #{customerId} ORDER BY id")
    List<Account> accounts(long customerId);

    @Insert("""
            INSERT INTO account (customer_id, type, name, balance)
            VALUES (#{customerId}, #{type}, #{name}, #{balance})
            """)
    int insert(Account a);

    @Insert("""
            INSERT INTO account (customer_id, type, name, balance)
            VALUES (#{customerId}, #{type}, #{name}, #{balance}) ON CONFLICT DO NOTHING
            """)
    int insertIfAbsent(Account a);

    @Update("""
            UPDATE account SET type = #{type}, name = #{name}, balance = #{balance}
            WHERE id = #{id} AND customer_id = #{customerId}
            """)
    int update(Account a);

    @Delete("DELETE FROM account WHERE id = #{id} AND customer_id = #{customerId}")
    int delete(@Param("customerId") long customerId, @Param("id") long id);

    @Select("SELECT amount FROM budget WHERE customer_id = #{customerId}")
    Long budget(long customerId);

    @Update("UPDATE budget SET amount = #{amount} WHERE customer_id = #{customerId}")
    int updateBudget(@Param("customerId") long customerId, @Param("amount") long amount);

    @Insert("INSERT INTO budget (customer_id, amount) VALUES (#{customerId}, #{amount}) ON CONFLICT DO NOTHING")
    int insertBudget(@Param("customerId") long customerId, @Param("amount") long amount);
}
