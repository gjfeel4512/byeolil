package com.byeolil.mapper;

import com.byeolil.domain.Customer;
import com.byeolil.domain.Guardian;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface CustomerMapper {

    @Select("SELECT * FROM customer ORDER BY id")
    List<Customer> findAll();

    @Select("SELECT * FROM customer WHERE id = #{id}")
    Customer find(long id);

    @Insert("""
            INSERT INTO customer (id, name, birth_year, region, phone)
            VALUES (#{id}, #{name}, #{birthYear}, #{region}, #{phone})
            ON CONFLICT DO NOTHING
            """)
    int insert(Customer c);

    /** 보호자 변경을 고객 단위로 직렬화한다. */
    @Select("SELECT id FROM customer WHERE id = #{id} FOR UPDATE")
    Long lock(long id);

    @Select("SELECT * FROM guardian WHERE customer_id = #{customerId} ORDER BY id")
    List<Guardian> guardians(long customerId);

    @Insert("""
            INSERT INTO guardian (customer_id, name, relation, phone)
            VALUES (#{customerId}, #{name}, #{relation}, #{phone})
            """)
    int insertGuardian(Guardian g);

    @Update("""
            UPDATE guardian SET name = #{name}, relation = #{relation}, phone = #{phone}
            WHERE id = #{id} AND customer_id = #{customerId}
            """)
    int updateGuardian(Guardian g);

    @Delete("DELETE FROM guardian WHERE id = #{id} AND customer_id = #{customerId}")
    int deleteGuardian(@Param("customerId") long customerId, @Param("id") long id);
}
