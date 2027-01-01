package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.pojo.vo.screen.ScreenPopVO;
import com.itxinfei.callcenter.aster.service.support.ScreenPopService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.rsp.R;

/**
 * 来电弹屏接口
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "来电弹屏")
@RestController
@RequestMapping("/screen-pop")
@RequiredArgsConstructor
public class ScreenPopController {

    private final ScreenPopService screenPopService;

    @Operation(summary = "按坐席取当前来电弹屏数据")
    @GetMapping("/call")
    public R<ScreenPopVO> call(@RequestParam Long seatId) {
        return R.data(screenPopService.popup(seatId));
    }
}
