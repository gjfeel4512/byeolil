package com.byeolil.mapper;

import com.byeolil.domain.AppState;
import com.byeolil.domain.BatchRun;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface SystemMapper {

    @Select("SELECT clock_now, eval_start, eval_end, data_end FROM app_state WHERE id = 1")
    AppState state();

    @Delete("DELETE FROM app_state")
    int deleteState();

    @Insert("""
            INSERT INTO app_state (id, clock_now, eval_start, eval_end, data_end)
            VALUES (1, #{clockNow}, #{evalStart}, #{evalEnd}, #{dataEnd})
            """)
    int insertState(AppState s);

    @Update("UPDATE app_state SET clock_now = #{now} WHERE id = 1")
    int setClock(LocalDateTime now);

    @Select("SELECT * FROM batch_run ORDER BY base_date DESC LIMIT 1")
    BatchRun lastBatch();

    @Delete("DELETE FROM batch_run WHERE base_date >= #{from}")
    int deleteBatchFrom(LocalDate from);

    @Delete("DELETE FROM batch_run WHERE base_date = #{date}")
    int deleteBatch(LocalDate date);

    @Insert("""
            INSERT INTO batch_run (base_date, status, customers, failures, detections, cases)
            VALUES (#{baseDate}, #{status}, #{customers}, #{failures}, #{detections}, #{cases})
            """)
    int insertBatch(BatchRun b);
}
