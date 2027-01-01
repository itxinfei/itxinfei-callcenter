package com.itxinfei.callcenter.aster.pojo.vo.seat;

import lombok.Data;

import java.time.LocalDate;

/**
 * 坐席排班分页查询条件。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class SeatScheduleQueryVO {

    /** 起始日期（含），格式 yyyy-MM-dd；为空不限 */
    private LocalDate workDateStart;

    /** 结束日期（含），格式 yyyy-MM-dd；为空不限 */
    private LocalDate workDateEnd;

    /** 坐席ID；为空不限 */
    private Long seatId;

    /** 班次ID；为空不限 */
    private Long shiftId;

    private Integer pageNum = 1;

    private Integer pageSize = 20;
}
