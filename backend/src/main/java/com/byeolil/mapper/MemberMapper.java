package com.byeolil.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface MemberMapper {

    record Login(String password, long customerId) {
    }

    @Select("SELECT password, customer_id FROM member WHERE login_id = #{loginId}")
    Login find(String loginId);

    @Select("SELECT login_id FROM member WHERE customer_id = #{customerId}")
    String loginId(long customerId);

    /** 이미 있는 회원의 비밀번호는 바꾸지 않는다. */
    @Insert("""
            INSERT INTO member (login_id, password, customer_id) VALUES (#{loginId}, #{password}, #{customerId})
            ON CONFLICT DO NOTHING
            """)
    int insert(@Param("loginId") String loginId, @Param("password") String password,
               @Param("customerId") long customerId);

    @Update("UPDATE member SET password = #{password}")
    int changeAll(String password);
}
